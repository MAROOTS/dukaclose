package com.dukaclose.api.inventory;

import com.dukaclose.api.auth.User;
import com.dukaclose.api.auth.UserRepository;
import com.dukaclose.api.business.AccessService;
import com.dukaclose.api.business.Shop;
import com.dukaclose.api.common.ApiException;
import com.dukaclose.api.common.IdempotencyLock;
import com.dukaclose.api.common.RecordStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

import com.dukaclose.api.day.DayStatus;
import com.dukaclose.api.day.ShopDay;
import com.dukaclose.api.day.ShopDayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StockService {

    private static final BigDecimal MAX_QUANTITY = new BigDecimal("99999999");

    private final AccessService access;
    private final ItemRepository items;
    private final ShopInventoryRepository inventory;
    private final StockMovementRepository movements;
    private final UserRepository users;
    private final ShopDayRepository days;
    private final IdempotencyLock locks;
    private final JdbcTemplate jdbc;
    
  public  record Mismatch(UUID itemId, BigDecimal onHand, BigDecimal ledgerSum) {}

    private UUID openDayId(UUID shopId) {
        return days.findLockedForShare(shopId, DayStatus.OPEN).map(ShopDay::getId).orElse(null);
    }

    // ------------------------------------------------------------------ stock in

    @Transactional
    public MovementResponse openingStock(UUID userId, UUID shopId, UUID itemId, StockInRequest request) {
        return stockIn(MovementType.OPENING, userId, shopId, itemId, request);
    }

    @Transactional
    public MovementResponse receive(UUID userId, UUID shopId, UUID itemId, StockInRequest request) {
        return stockIn(MovementType.RECEIPT, userId, shopId, itemId, request);
    }

    private MovementResponse stockIn(MovementType type, UUID userId, UUID shopId, UUID itemId, StockInRequest req) {
        Shop shop = access.requireShopOwner(userId, shopId).shop();
        locks.acquire(shopId, req.requestId());

        Optional<StockMovement> replay = movements.findByShopIdAndRequestId(shopId, req.requestId());
        if (replay.isPresent()) {
            return replayOf(replay.get(), type, itemId);
        }

        Item item = activeItem(shop, itemId);
        BigDecimal quantity = resolveQuantity(item, req.quantity(), req.packs());

        // Lock order everywhere: the day first, then the stock row. A sale does the same.
        UUID dayId = openDayId(shopId);
        ShopInventory row = lockOrCreate(shop, itemId);

        // checked under the row lock, so two people recording opening stock at once cannot both pass
        if (type == MovementType.OPENING && movements.existsByShopIdAndItemId(shopId, itemId)) {
            throw ApiException.conflict("OPENING_ALREADY_SET",
                    "Starting stock was already recorded for this item. Record a new delivery, or correct the stock instead.");
        }

        BigDecimal paid = BigDecimal.valueOf(req.totalCostMinor());
        BigDecimal newOnHand = row.getOnHand().add(quantity);
        BigDecimal newAverage = row.getOnHand().multiply(row.getAverageCost()).add(paid)
                .divide(newOnHand, 4, RoundingMode.HALF_UP);
        BigDecimal unitCost = paid.divide(quantity, 4, RoundingMode.HALF_UP);

        row.applyStockIn(newOnHand, newAverage);
        StockMovement movement = movements.saveAndFlush(new StockMovement(
                shop.getBusinessId(), shopId, dayId, itemId, req.requestId(), type, quantity, newOnHand,
                unitCost, req.totalCostMinor(), null, cleanNote(req.note()), userId));
        return MovementResponse.of(movement, nameOf(userId));
    }

    // ----------------------------------------------------------------- adjustments

    @Transactional
    public MovementResponse adjust(UUID userId, UUID shopId, UUID itemId, AdjustStockRequest req) {
        Shop shop = access.requireShopOwner(userId, shopId).shop();
        locks.acquire(shopId, req.requestId());

        Optional<StockMovement> replay = movements.findByShopIdAndRequestId(shopId, req.requestId());
        if (replay.isPresent()) {
            return replayOf(replay.get(), MovementType.ADJUSTMENT, itemId);
        }

        Item item = activeItem(shop, itemId);
        BigDecimal delta = req.quantityDelta();
        if (delta.signum() == 0) {
            throw ApiException.badRequest("INVALID_QUANTITY", "An adjustment cannot be zero");
        }
        checkReasonMatchesDirection(req.reason(), delta);
        if (delta.abs().compareTo(MAX_QUANTITY) > 0 || !item.getUnit().fitsScale(delta)) {
            throw ApiException.badRequest("INVALID_QUANTITY", "That quantity is not valid for " + item.getUnit());
        }
        delta = delta.setScale(3, RoundingMode.UNNECESSARY);

        // An adjustment changes the day's profit (shrinkage), so like a sale it belongs to an open day's close.
        UUID dayId = openDayId(shopId);                         // the day first, then the stock row
        if (dayId == null) {
            throw ApiException.conflict("NO_OPEN_DAY", "Open today’s book before adjusting stock.");
        }
        ShopInventory row = delta.signum() > 0
                ? lockOrCreate(shop, itemId)
                : inventory.findForUpdate(shopId, itemId).orElseThrow(() -> insufficient(BigDecimal.ZERO));

        BigDecimal newOnHand = row.getOnHand().add(delta);
        if (newOnHand.signum() < 0) {
            throw insufficient(row.getOnHand());
        }

        BigDecimal costAtTheTime = row.getAverageCost();        // stock leaves (or is found) at the current average
        row.applyAdjustment(newOnHand);
        StockMovement movement = movements.saveAndFlush(new StockMovement(
                shop.getBusinessId(), shopId, dayId, itemId, req.requestId(), MovementType.ADJUSTMENT, delta, newOnHand,
                costAtTheTime, null, req.reason(), cleanNote(req.note()), userId));
        return MovementResponse.of(movement, nameOf(userId));
    }

    // --------------------------------------------------------------------- history

    @Transactional(readOnly = true)
    public List<MovementResponse> history(UUID userId, UUID shopId, UUID itemId, int limit) {
        Shop shop = access.requireShopOwner(userId, shopId).shop();
        items.findByIdAndBusinessId(itemId, shop.getBusinessId())      // archived items keep their history
                .orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "No such item in this business"));

        List<StockMovement> rows = movements.findByShopIdAndItemIdOrderBySeqDesc(
                shopId, itemId, PageRequest.of(0, Math.min(Math.max(limit, 1), 200)));

        Map<UUID, String> names = users.findAllById(rows.stream().map(StockMovement::getCreatedBy).distinct().toList())
                .stream().collect(Collectors.toMap(User::getId, User::getDisplayName));
        return rows.stream().map(m -> MovementResponse.of(m, names.getOrDefault(m.getCreatedBy(), ""))).toList();
    }

    // -------------------------------------------------------------- reconciliation

    /**
     * Compares every on_hand balance with the sum of its ledger. An empty list means everything reconciles.
     * Package-private on purpose: it does no access check, so it is never exposed through the API.
     */
 public List<Mismatch> findMismatches(UUID shopId) {
        Map<UUID, BigDecimal> ledger = new HashMap<>();
        for (Object[] row : movements.sumByItem(shopId)) {
            ledger.put((UUID) row[0], (BigDecimal) row[1]);
        }
        List<Mismatch> bad = new ArrayList<>();
        for (ShopInventory row : inventory.findByShopId(shopId)) {
            BigDecimal sum = ledger.getOrDefault(row.getItemId(), BigDecimal.ZERO);
            if (row.getOnHand().compareTo(sum) != 0) {
                bad.add(new Mismatch(row.getItemId(), row.getOnHand(), sum));
            }
        }
        return bad;
    }

    // --------------------------------------------------------------------- helpers

    private Item activeItem(Shop shop, UUID itemId) {
        return items.findByIdAndBusinessId(itemId, shop.getBusinessId())
                .filter(i -> i.getStatus() == RecordStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "No such item in this business"));
    }

    /** Creating the row cannot collide with another request creating it at the same moment. */
    private ShopInventory lockOrCreate(Shop shop, UUID itemId) {
        jdbc.update("insert into shop_inventory (id, shop_id, business_id, item_id) "
                        + "values (gen_random_uuid(), ?, ?, ?) on conflict (shop_id, item_id) do nothing",
                shop.getId(), shop.getBusinessId(), itemId);
        return inventory.findForUpdate(shop.getId(), itemId).orElseThrow();
    }

    private BigDecimal resolveQuantity(Item item, BigDecimal quantity, BigDecimal packs) {
        if ((quantity == null) == (packs == null)) {
            throw ApiException.badRequest("INVALID_QUANTITY", "Enter either a quantity or a number of packs, not both");
        }
        BigDecimal result;
        if (packs != null) {
            if (item.getPackSize() == null) {
                throw ApiException.badRequest("NO_PACK", "This item has no pack size. Enter a quantity instead.");
            }
            result = packs.multiply(item.getPackSize());
        } else {
            result = quantity;
        }
        if (result.signum() <= 0 || result.compareTo(MAX_QUANTITY) > 0) {
            throw ApiException.badRequest("INVALID_QUANTITY", "That quantity is not valid");
        }
        if (!item.getUnit().fitsScale(result)) {
            throw ApiException.badRequest("INVALID_QUANTITY", "That quantity has too many decimals for " + item.getUnit());
        }
        return result.setScale(3, RoundingMode.UNNECESSARY);
    }

    private void checkReasonMatchesDirection(AdjustmentReason reason, BigDecimal delta) {
        boolean mustRemove = reason == AdjustmentReason.DAMAGED || reason == AdjustmentReason.EXPIRED
                || reason == AdjustmentReason.LOST;
        if (mustRemove && delta.signum() > 0) {
            throw ApiException.badRequest("INVALID_REASON", reason + " must remove stock, not add it");
        }
        if (reason == AdjustmentReason.FOUND && delta.signum() < 0) {
            throw ApiException.badRequest("INVALID_REASON", "FOUND must add stock, not remove it");
        }
    }

    private MovementResponse replayOf(StockMovement existing, MovementType type, UUID itemId) {
        if (!existing.getItemId().equals(itemId) || existing.getMovementType() != type) {
            throw ApiException.conflict("IDEMPOTENCY_CONFLICT", "That request id was already used for something else");
        }
        return MovementResponse.of(existing, nameOf(existing.getCreatedBy()));
    }

    private ApiException insufficient(BigDecimal onHand) {
        return ApiException.conflict("INSUFFICIENT_STOCK",
                "There is only " + onHand.stripTrailingZeros().toPlainString() + " in stock.");
    }

    private String cleanNote(String note) {
        return note == null || note.isBlank() ? null : note.trim();
    }

    private String nameOf(UUID userId) {
        return users.findById(userId).map(User::getDisplayName).orElse("");
    }
}
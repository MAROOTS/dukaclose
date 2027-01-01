// InventoryService.java
package com.dukaclose.api.inventory;

import com.dukaclose.api.audit.AuditKind;
import com.dukaclose.api.audit.ChangeLogService;
import com.dukaclose.api.business.AccessService;
import com.dukaclose.api.business.Role;
import com.dukaclose.api.business.Shop;
import com.dukaclose.api.common.ApiException;
import com.dukaclose.api.common.RecordStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final AccessService access;
    private final ItemRepository items;
    private final ProductRepository products;
    private final ShopInventoryRepository inventory;
    private final StockMovementRepository movements;
    private final ChangeLogService changeLog;

    /** Owners and assigned cashiers may read. Only owners see cost. */
    @Transactional(readOnly = true)
    public List<InventoryRow> list(UUID userId, UUID shopId) {
        AccessService.ShopContext ctx = access.requireShopAccess(userId, shopId);
        boolean owner = ctx.role() == Role.OWNER;

        Map<UUID, ShopInventory> rows = inventory.findByShopId(shopId).stream()
                .collect(Collectors.toMap(ShopInventory::getItemId, Function.identity()));

        Set<UUID> stocked = inventory.findStockedItemIds(shopId);
        Map<UUID, String> productNames = products.findByBusinessId(ctx.shop().getBusinessId()).stream()
                .collect(Collectors.toMap(Product::getId, Product::getName));

        return items.findByBusinessIdAndStatusOrderByNameAsc(ctx.shop().getBusinessId(), RecordStatus.ACTIVE)
                .stream()
                .map(item -> InventoryRow.of(item, rows.get(item.getId()),
                        item.getProductId() == null ? null : productNames.get(item.getProductId()),
                        stocked.contains(item.getId()), owner))
                .toList();
    }

    @Transactional
    public InventoryRow update(UUID ownerId, UUID shopId, UUID itemId, UpdateShopItemRequest request) {
        Shop shop = access.requireShopOwner(ownerId, shopId).shop();

        Item item = items.findByIdAndBusinessId(itemId, shop.getBusinessId())
                .filter(i -> i.getStatus() == RecordStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "No such item in this business"));

        if (!item.getUnit().fitsScale(request.reorderLevel())) {
            throw ApiException.badRequest("INVALID_QUANTITY", "That reorder level has too many decimals for " + item.getUnit());
        }

        ShopPrices.require(request.priceMinor(), request.lowestPriceMinor());

        ShopInventory row = inventory.findForUpdate(shopId, itemId)
                .orElseGet(() -> new ShopInventory(shopId, shop.getBusinessId(), itemId, null, null));
        Long oldPrice = row.getPriceMinor();
        Long oldLowest = row.getLowestPriceMinor();
        BigDecimal oldReorder = row.getReorderLevel();
        row.update(request.priceMinor(), request.lowestPriceMinor(), request.reorderLevel());
        inventory.save(row);

        ShopPrices.logChange(changeLog, shop.getBusinessId(), shopId, item, ownerId, oldPrice, oldLowest,
                request.priceMinor(), request.lowestPriceMinor());
        if (oldReorder.compareTo(request.reorderLevel()) != 0) {
            changeLog.record(shop.getBusinessId(), shopId, AuditKind.REORDER_LEVEL_CHANGED, "SHOP_ITEM", itemId, ownerId,
                    ChangeLogService.map("item", item.getName(), "reorderLevel", oldReorder),
                    ChangeLogService.map("item", item.getName(), "reorderLevel", request.reorderLevel()));
        }
        String productName = item.getProductId() == null ? null
                : products.findById(item.getProductId()).map(Product::getName).orElse(null);
        return InventoryRow.of(item, row, productName, movements.existsByShopIdAndItemId(shopId, itemId), true);
    }

}
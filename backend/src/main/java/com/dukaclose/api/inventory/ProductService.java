package com.dukaclose.api.inventory;

import com.dukaclose.api.audit.AuditKind;
import com.dukaclose.api.audit.ChangeLogService;
import com.dukaclose.api.business.AccessService;
import com.dukaclose.api.business.Shop;
import com.dukaclose.api.business.ShopRepository;
import com.dukaclose.api.common.ApiException;
import com.dukaclose.api.common.IdempotencyLock;
import com.dukaclose.api.common.RecordStatus;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Products that come in sizes and colours. It does in one step what would otherwise be done size by size. Stock always
 * goes through StockService, so every piece is in the same ledger as everything else the shop sells.
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    private static final long MAX_COST_MINOR = 10_000_000_000L;

    private final AccessService access;
    private final ProductRepository products;
    private final ItemRepository items;
    private final ShopRepository shops;
    private final ShopInventoryRepository inventory;
    private final StockMovementRepository movements;
    private final StockService stock;
    private final ChangeLogService changeLog;
    private final IdempotencyLock locks;

    private record Spec(String size, String colour, long quantity) {}

    private record Prices(Long price, Long lowest) {}

    // ------------------------------------------------------------------ create

    @Transactional
    public ProductResponse create(UUID ownerId, UUID shopId, ProductRequests.Create request) {
        Shop shop = access.requireShopOwner(ownerId, shopId).shop();
        UUID businessId = shop.getBusinessId();
        String name = Product.clean(request.name());
        locks.acquire(shopId, request.requestId());

        Optional<Product> saved = products.findByBusinessIdAndRequestId(businessId, request.requestId());
        if (saved.isPresent()) {
            if (!saved.get().getName().equalsIgnoreCase(name)) {
                throw ApiException.conflict("IDEMPOTENCY_CONFLICT", "That request id was already used for something else");
            }
            return response(saved.get(), request.variants().size(), total(request.variants()));
        }

        if (products.findByBusinessIdAndNameIgnoreCase(businessId, name).isPresent()
                || items.findByBusinessIdAndNameIgnoreCase(businessId, name).isPresent()) {
            throw ApiException.conflict("ITEM_NAME_TAKEN", "You already have an item with that name");
        }
        ShopPrices.require(request.priceMinor(), request.lowestPriceMinor());
        List<Spec> specs = specs(request.variants(), request.costEachMinor());

        Product product = products.saveAndFlush(new Product(businessId, name, request.requestId()));
        Prices prices = new Prices(request.priceMinor(), request.lowestPriceMinor());
        List<Item> created = addItems(product, specs, ownerId, shopOfBusiness -> prices);
        openingStock(ownerId, shopId, created, specs, request.costEachMinor());
        return response(product, created.size(), total(request.variants()));
    }

    /** New sizes or colours of something already sold. They take the price the others have in each shop. */
    @Transactional
    public ProductResponse addVariants(UUID ownerId, UUID shopId, UUID productId, ProductRequests.AddVariants request) {
        Shop shop = access.requireShopOwner(ownerId, shopId).shop();
        Product product = find(shop, productId);
        List<Spec> specs = specs(request.variants(), request.costEachMinor());

        List<Item> siblings = items.findByProductIdOrderByNameAsc(productId);
        List<Item> created = addItems(product, specs, ownerId, s -> siblings.stream()
                .map(i -> inventory.findByShopIdAndItemId(s.getId(), i.getId()).orElse(null))
                .filter(row -> row != null && row.getPriceMinor() != null)
                .findFirst().map(row -> new Prices(row.getPriceMinor(), row.getLowestPriceMinor()))
                .orElse(new Prices(null, null)));
        openingStock(ownerId, shopId, created, specs, request.costEachMinor());
        return response(product, created.size(), total(request.variants()));
    }

    // ------------------------------------------------------------------- price

    @Transactional
    public ProductResponse setPrice(UUID ownerId, UUID shopId, UUID productId, ProductRequests.SetPrice request) {
        Shop shop = access.requireShopOwner(ownerId, shopId).shop();
        Product product = find(shop, productId);
        ShopPrices.require(request.priceMinor(), request.lowestPriceMinor());

        List<Item> sorted = active(productId);
        Map<Item, Prices> before = new LinkedHashMap<>();
        for (Item item : sorted) {
            ShopInventory row = inventory.findForUpdate(shopId, item.getId())
                    .orElseGet(() -> new ShopInventory(shopId, shop.getBusinessId(), item.getId(), null, null));
            before.put(item, new Prices(row.getPriceMinor(), row.getLowestPriceMinor()));
            row.update(request.priceMinor(), request.lowestPriceMinor(), row.getReorderLevel());
            inventory.save(row);
        }

        // one line in the history when they all had the same price, otherwise one for each that changed
        Set<Prices> old = new HashSet<>(before.values());
        if (old.size() == 1) {
            Prices was = old.iterator().next();
            ShopPrices.logChange(changeLog, shop.getBusinessId(), shopId, product.getName(), sorted.get(0).getId(), ownerId,
                    was.price(), was.lowest(), request.priceMinor(), request.lowestPriceMinor());
        } else {
            before.forEach((item, was) -> ShopPrices.logChange(changeLog, shop.getBusinessId(), shopId, item, ownerId,
                    was.price(), was.lowest(), request.priceMinor(), request.lowestPriceMinor()));
        }
        return response(product, sorted.size(), 0);
    }

    // ---------------------------------------------------------------- deliveries

    /** One delivery of many sizes, saved together or not at all. Sending it twice counts it once. */
    @Transactional
    public ProductResponse receive(UUID ownerId, UUID shopId, UUID productId, ProductRequests.Delivery request) {
        Shop shop = access.requireShopOwner(ownerId, shopId).shop();
        Product product = find(shop, productId);
        locks.acquire(shopId, request.requestId());

        Map<UUID, Item> mine = active(productId).stream().collect(Collectors.toMap(Item::getId, Function.identity()));
        Set<UUID> seen = new HashSet<>();
        long pieces = 0;
        int saved = 0;
        boolean different = false;
        for (ProductRequests.DeliveryLine line : request.lines()) {
            if (!mine.containsKey(line.itemId())) {
                throw ApiException.notFound("ITEM_NOT_FOUND", "One of the sizes does not belong to this item.");
            }
            if (!seen.add(line.itemId())) {
                throw ApiException.badRequest("INVALID_LINES", "The same size appears twice. Combine it into one line.");
            }
            long quantity = pieces(line.quantity());
            cost(quantity, request.costEachMinor());
            pieces += quantity;
            Optional<StockMovement> earlier = movements.findByShopIdAndRequestId(shopId, lineId(request.requestId(), line.itemId()));
            if (earlier.isPresent()) {
                saved++;
                different |= earlier.get().getQuantityDelta().compareTo(line.quantity()) != 0;
            }
        }
        if (saved == request.lines().size() && !different) return response(product, saved, pieces);
        if (saved > 0) {
            throw ApiException.conflict("IDEMPOTENCY_CONFLICT",
                    "This delivery was already saved with other quantities. Check the stock before you save it again.");
        }

        // the same order a sale locks them in, so the two can never block each other for good
        request.lines().stream().sorted(Comparator.comparing(ProductRequests.DeliveryLine::itemId)).forEach(line ->
                stock.receive(ownerId, shopId, line.itemId(), new StockInRequest(
                        lineId(request.requestId(), line.itemId()), line.quantity(), null,
                        cost(pieces(line.quantity()), request.costEachMinor()), null)));
        return response(product, request.lines().size(), pieces);
    }

    // ------------------------------------------------------------------- helpers

    private Product find(Shop shop, UUID productId) {
        return products.findByIdAndBusinessId(productId, shop.getBusinessId())
                .orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "No such item in this business"));
    }

    private List<Item> active(UUID productId) {
        return items.findByProductIdOrderByNameAsc(productId).stream()
                .filter(i -> i.getStatus() == RecordStatus.ACTIVE)
                .sorted(Comparator.comparing(Item::getId)).toList();
    }

    /** Creates the items, and prices them in every active shop of the business. */
    private List<Item> addItems(Product product, List<Spec> specs, UUID ownerId, Function<Shop, Prices> pricesFor) {
        List<Item> created = new ArrayList<>();
        for (Spec s : specs) {
            Item item = new Item(product, s.size(), s.colour());
            if (items.findByBusinessIdAndNameIgnoreCase(product.getBusinessId(), item.getName()).isPresent()) {
                throw ApiException.conflict("ITEM_NAME_TAKEN", "You already have " + item.getName() + ".");
            }
            created.add(item);
        }
        items.saveAllAndFlush(created);

        UUID first = created.get(0).getId();
        changeLog.record(product.getBusinessId(), null, AuditKind.ITEM_CREATED, "ITEM", first, ownerId, null,
                ChangeLogService.map("name", product.getName(), "unit", Unit.PIECE.name(), "variants", created.size()));

        for (Shop shop : shops.findByBusinessId(product.getBusinessId())) {
            if (shop.getStatus() != RecordStatus.ACTIVE) continue;
            Prices prices = pricesFor.apply(shop);
            if (prices.price() == null) continue;
            inventory.saveAllAndFlush(created.stream().map(i -> new ShopInventory(shop.getId(), product.getBusinessId(),
                    i.getId(), prices.price(), prices.lowest())).toList());
            ShopPrices.logChange(changeLog, product.getBusinessId(), shop.getId(), product.getName(), first, ownerId,
                    null, null, prices.price(), prices.lowest());
        }
        return created;
    }

    private void openingStock(UUID ownerId, UUID shopId, List<Item> created, List<Spec> specs, Long costEach) {
        for (int i = 0; i < created.size(); i++) {
            long quantity = specs.get(i).quantity();
            if (quantity == 0) continue;
            stock.openingStock(ownerId, shopId, created.get(i).getId(), new StockInRequest(UUID.randomUUID(),
                    BigDecimal.valueOf(quantity), null, cost(quantity, costEach), null));
        }
    }

    private static List<Spec> specs(List<ProductRequests.Variant> variants, Long costEach) {
        Set<String> seen = new HashSet<>();
        List<Spec> result = new ArrayList<>();
        for (ProductRequests.Variant v : variants) {
            String size = Product.clean(v.size());
            String colour = Product.clean(v.colour());
            if (size == null && colour == null) {
                throw ApiException.badRequest("INVALID_VARIANT", "Every line needs a size or a colour.");
            }
            if (!seen.add(Product.itemName("", size, colour).toLowerCase(Locale.ROOT))) {
                throw ApiException.badRequest("INVALID_VARIANT", "The same size and colour appears twice.");
            }
            long quantity = pieces(v.quantity());
            if (quantity > 0 && costEach == null) {
                throw ApiException.badRequest("COST_REQUIRED", "Enter what one cost you. Use 0 if it was free.");
            }
            if (quantity > 0) cost(quantity, costEach);
            result.add(new Spec(size, colour, quantity));
        }
        return result;
    }

    private static long cost(long quantity, long costEach) {
        long total = Math.multiplyExact(quantity, costEach);
        if (total > MAX_COST_MINOR) {
            throw ApiException.badRequest("INVALID_QUANTITY", "That is too much stock value. Check the numbers.");
        }
        return total;
    }

    private static long total(List<ProductRequests.Variant> variants) {
        return variants.stream().mapToLong(v -> pieces(v.quantity())).sum();
    }

    private static long pieces(BigDecimal quantity) {
        return quantity == null ? 0 : quantity.longValueExact();
    }

    /** Each size in a delivery needs its own id in the ledger, and the same one when the delivery is sent again. */
    private static UUID lineId(UUID requestId, UUID itemId) {
        return UUID.nameUUIDFromBytes((requestId + ":" + itemId).getBytes(StandardCharsets.UTF_8));
    }

    private static ProductResponse response(Product product, int variants, long quantity) {
        return new ProductResponse(product.getId(), product.getName(), variants, quantity);
    }
}

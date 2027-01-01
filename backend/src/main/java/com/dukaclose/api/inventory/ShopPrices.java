// ShopPrices.java
package com.dukaclose.api.inventory;

import com.dukaclose.api.audit.AuditKind;
import com.dukaclose.api.audit.ChangeLogService;
import com.dukaclose.api.common.ApiException;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** The rules for an item's normal and lowest price, and how a change to either is written in the history. */
final class ShopPrices {
    private ShopPrices() {}

    /** No lowest price means a fixed price. Otherwise it must leave room to bargain, and never be free. */
    static boolean valid(Long priceMinor, Long lowestPriceMinor) {
        return lowestPriceMinor == null
                || (priceMinor != null && lowestPriceMinor > 0 && lowestPriceMinor < priceMinor);
    }

    static void require(Long priceMinor, Long lowestPriceMinor) {
        if (!valid(priceMinor, lowestPriceMinor)) {
            throw ApiException.badRequest("INVALID_LOWEST_PRICE",
                    "The lowest price must be more than 0 and below the selling price.");
        }
    }

    /** One PRICE_CHANGED event when either price changed. A save that changes nothing is not an event. */
    static void logChange(ChangeLogService log, UUID businessId, UUID shopId, Item item, UUID actorId,
                          Long oldPrice, Long oldLowest, Long newPrice, Long newLowest) {
        logChange(log, businessId, shopId, item.getName(), item.getId(), actorId, oldPrice, oldLowest, newPrice, newLowest);
    }

    /** The same under another name: one entry for a product instead of one for each of its sizes. */
    static void logChange(ChangeLogService log, UUID businessId, UUID shopId, String name, UUID itemId, UUID actorId,
                          Long oldPrice, Long oldLowest, Long newPrice, Long newLowest) {
        if (Objects.equals(oldPrice, newPrice) && Objects.equals(oldLowest, newLowest)) return;
        boolean bargaining = oldLowest != null || newLowest != null;
        log.record(businessId, shopId, AuditKind.PRICE_CHANGED, "SHOP_ITEM", itemId, actorId,
                state(name, oldPrice, oldLowest, bargaining), state(name, newPrice, newLowest, bargaining));
    }

    private static Map<String, Object> state(String name, Long price, Long lowest, boolean bargaining) {
        Map<String, Object> state = ChangeLogService.map("item", name, "priceMinor", price);
        if (bargaining) state.put("lowestPriceMinor", lowest);
        return state;
    }
}

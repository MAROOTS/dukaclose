// ShopService.java
package com.dukaclose.api.business;

import com.dukaclose.api.audit.AuditKind;
import com.dukaclose.api.audit.ChangeLogService;
import com.dukaclose.api.common.ApiException;
import com.dukaclose.api.platform.SubscriptionService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ShopService {

    private final AccessService access;
    private final ShopRepository shops;
    private final ChangeLogService changeLog;
    private final SubscriptionService subscriptions;

    @Transactional
    public ShopResponse create(UUID userId, CreateShopRequest request) {
        Business business = access.requireBusinessOwner(userId, request.businessId());
        subscriptions.requireCanAddShop(business.getId());   // full access, and room on the plan for one more
        String name = request.name().trim();
        if (shops.existsByBusinessIdAndName(business.getId(), name)) {
            throw ApiException.conflict("SHOP_NAME_TAKEN", "You already have a shop with that name");
        }
        Shop shop = shops.saveAndFlush(new Shop(business.getId(), name));
        changeLog.record(business.getId(), shop.getId(), AuditKind.SHOP_CREATED, "SHOP", shop.getId(), userId, null,
                ChangeLogService.map("name", name));
        return ShopResponse.of(shop, Role.OWNER);
    }

    @Transactional(readOnly = true)
    public List<ShopResponse> list(UUID userId) {
        return access.accessibleShops(userId).stream()
                .map(c -> ShopResponse.of(c.shop(), c.role()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ShopResponse get(UUID userId, UUID shopId) {
        AccessService.ShopContext ctx = access.requireShopAccess(userId, shopId);
        return ShopResponse.of(ctx.shop(), ctx.role());
    }
}

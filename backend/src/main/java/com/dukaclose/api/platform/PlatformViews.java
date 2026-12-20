package com.dukaclose.api.platform;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the platform console sees. Deliberately only who the client is and where their subscription stands:
 * never a sale, a debt, a stock figure or any other shop record.
 */
public final class PlatformViews {

    private PlatformViews() {}

    public record ClientSummary(UUID businessId, String name, boolean businessActive, String ownerName,
                                String ownerPhone, String planCode, String planName, Integer maxShops, int shopCount,
                                SubscriptionState state, LocalDate trialEndsOn, LocalDate paidUntil, Long daysLeft,
                                boolean billingExempt, String signupSource, Instant createdAt) {}

    public record ClientDetail(ClientSummary summary, String notes, Instant approvedAt, List<Owner> owners,
                               List<ShopRef> shops, List<Payment> payments) {}

    public record Owner(UUID userId, String displayName, String phone, boolean active, boolean mustChangePassword) {}

    public record ShopRef(UUID id, String name, boolean active) {}

    public record Payment(UUID id, long amountMinor, String method, String reference, LocalDate periodFrom,
                          LocalDate periodTo, String note, String recordedBy, Instant createdAt) {}

    public record Plan(String code, String name, Integer maxShops, Long monthlyPriceMinor, boolean active,
                       int sortOrder, int clients) {}

    public record Event(long seq, String kind, UUID businessId, String businessName, String actorName,
                        Map<String, Object> details, Instant createdAt) {}
}

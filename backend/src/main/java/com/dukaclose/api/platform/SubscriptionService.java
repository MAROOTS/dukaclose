package com.dukaclose.api.platform;

import com.dukaclose.api.common.ApiException;
import com.dukaclose.api.day.BusinessClock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Reads a client's subscription and answers the questions the rest of the app asks about it. */
@Service
@RequiredArgsConstructor
public class SubscriptionService {

    public static final int DEFAULT_TRIAL_DAYS = 14;
    public static final int DEFAULT_GRACE_DAYS = 7;

    /** What a client's own screens show: enough for a banner and an "upgrade needed" message, nothing else. */
    public record SubscriptionView(SubscriptionState state, String planCode, String planName, Integer maxShops,
                                   int shopCount, LocalDate coveredUntil, Long daysLeft, boolean billingExempt) {}

    private static final String FACTS = "s.billing_exempt, s.state_override, s.trial_ends_on, s.paid_until";
    private static final RowMapper<SubscriptionFacts> FACTS_ROW = (rs, i) -> new SubscriptionFacts(
            rs.getBoolean("billing_exempt"), rs.getString("state_override"),
            rs.getObject("trial_ends_on", LocalDate.class), rs.getObject("paid_until", LocalDate.class));

    private final JdbcTemplate jdbc;
    private final BusinessClock clock;

    public LocalDate today() {
        return clock.today();
    }

    public int trialDays() {
        return setting("trial_days", DEFAULT_TRIAL_DAYS);
    }

    public int graceDays() {
        return setting("grace_days", DEFAULT_GRACE_DAYS);
    }

    /** Must a self-signup wait for the platform owner? Anything but a clear "false" means yes. */
    public boolean approvalRequired() {
        List<String> values = jdbc.queryForList("select value from platform_settings where key = 'require_approval'",
                String.class);
        return values.isEmpty() || !"false".equals(values.get(0).trim());
    }

    /** The state of the business this shop belongs to, or null when there is no such shop. */
    public SubscriptionState stateForShop(UUID shopId) {
        return state(jdbc.query("select " + FACTS + " from business_subscriptions s join shops sh "
                + "on sh.business_id = s.business_id where sh.id = ?", FACTS_ROW, shopId));
    }

    /** The state of this business, or null when there is no such business. */
    public SubscriptionState stateForBusiness(UUID businessId) {
        return state(jdbc.query("select " + FACTS + " from business_subscriptions s where s.business_id = ?",
                FACTS_ROW, businessId));
    }

    /**
     * Locks the client's subscription row, so two shops cannot be added at once past the limit, then refuses
     * unless the client has full access and room on their plan for one more shop.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void requireCanAddShop(UUID businessId) {
        record Row(SubscriptionFacts facts, String planName, Integer maxShops) {}
        List<Row> rows = jdbc.query("select " + FACTS + ", p.name, p.max_shops from business_subscriptions s "
                        + "join plans p on p.id = s.plan_id where s.business_id = ? for update of s",
                (rs, i) -> new Row(FACTS_ROW.mapRow(rs, i), rs.getString("name"), (Integer) rs.getObject("max_shops")),
                businessId);
        SubscriptionState state = SubscriptionPolicy.stateOf(rows.isEmpty() ? null : rows.get(0).facts(), today(), graceDays());
        if (state.access() != AccessLevel.FULL) {
            throw SubscriptionRefusal.exception(state);
        }
        Row row = rows.get(0);
        if (row.maxShops() != null && activeShops(businessId) >= row.maxShops()) {
            throw ApiException.conflict("PLAN_LIMIT", "Your %s plan allows %d %s. Ask Duka Close to move you to a bigger plan."
                    .formatted(row.planName(), row.maxShops(), row.maxShops() == 1 ? "shop" : "shops"));
        }
    }

    /** For anyone who works in this business, owner or cashier. Everyone else is refused. */
    @Transactional(readOnly = true)
    public SubscriptionView view(UUID userId, UUID businessId) {
        Boolean member = jdbc.queryForObject("""
                select exists (select 1 from businesses b where b.id = ? and b.status = 'ACTIVE')
                   and (exists (select 1 from business_memberships m where m.business_id = ? and m.user_id = ?
                                   and m.role = 'OWNER' and m.status = 'ACTIVE')
                     or exists (select 1 from shop_memberships m join shops s on s.id = m.shop_id
                                 where s.business_id = ? and m.user_id = ? and m.status = 'ACTIVE'
                                   and s.status = 'ACTIVE'))""",
                Boolean.class, businessId, businessId, userId, businessId, userId);
        if (!Boolean.TRUE.equals(member)) {
            throw ApiException.forbidden("FORBIDDEN", "You do not have access to this resource");
        }
        LocalDate today = today();
        int grace = graceDays();
        return jdbc.queryForObject("select " + FACTS + ", p.code, p.name, p.max_shops from business_subscriptions s "
                + "join plans p on p.id = s.plan_id where s.business_id = ?", (rs, i) -> {
            SubscriptionFacts facts = FACTS_ROW.mapRow(rs, i);
            return new SubscriptionView(SubscriptionPolicy.stateOf(facts, today, grace), rs.getString("code"),
                    rs.getString("name"), (Integer) rs.getObject("max_shops"), activeShops(businessId),
                    SubscriptionPolicy.coveredUntil(facts), SubscriptionPolicy.daysLeft(facts, today, grace),
                    facts.billingExempt());
        }, businessId);
    }

    /** The platform owner's own business: the biggest plan, never billed. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void makeHouseAccount(UUID businessId) {
        jdbc.update("""
                update business_subscriptions
                   set plan_id = (select id from plans where code = 'BUSINESS'), billing_exempt = true,
                       state_override = null, trial_ends_on = null, approved_at = now(), updated_at = now()
                 where business_id = ?""", businessId);
    }

    public int activeShops(UUID businessId) {
        Integer count = jdbc.queryForObject("select count(*) from shops where business_id = ? and status = 'ACTIVE'",
                Integer.class, businessId);
        return count == null ? 0 : count;
    }

    private SubscriptionState state(List<SubscriptionFacts> rows) {
        return rows.isEmpty() ? null : SubscriptionPolicy.stateOf(rows.get(0), today(), graceDays());
    }

    private int setting(String key, int fallback) {
        List<String> values = jdbc.queryForList("select value from platform_settings where key = ?", String.class, key);
        try {
            return values.isEmpty() ? fallback : Integer.parseInt(values.get(0).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}

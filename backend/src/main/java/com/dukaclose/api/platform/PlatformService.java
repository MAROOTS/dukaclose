package com.dukaclose.api.platform;

import com.dukaclose.api.auth.LoginThrottle;
import com.dukaclose.api.auth.PasswordPolicy;
import com.dukaclose.api.auth.User;
import com.dukaclose.api.auth.UserRepository;
import com.dukaclose.api.business.Business;
import com.dukaclose.api.business.BusinessMembership;
import com.dukaclose.api.business.BusinessMembershipRepository;
import com.dukaclose.api.business.BusinessRepository;
import com.dukaclose.api.business.Role;
import com.dukaclose.api.common.ApiException;
import com.dukaclose.api.common.JsonText;
import com.dukaclose.api.common.PhoneNumbers;
import com.dukaclose.api.common.RecordStatus;
import com.dukaclose.api.platform.PlatformViews.ClientDetail;
import com.dukaclose.api.platform.PlatformViews.ClientSummary;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Everything the platform owner does to clients, plans and settings. Every method first checks that the caller is a
 * platform admin, locks the client's subscription row before changing it, and writes one platform event.
 */
@Service
@RequiredArgsConstructor
public class PlatformService {

    private static final String SUMMARY = """
            select b.id, b.name, b.status, b.created_at, p.code, p.name as plan_name, p.max_shops,
                   s.billing_exempt, s.state_override, s.trial_ends_on, s.paid_until, s.signup_source,
                   (select count(*) from shops sh where sh.business_id = b.id and sh.status = 'ACTIVE') as shop_count,
                   o.display_name as owner_name, o.login_identifier as owner_phone
              from businesses b
              join business_subscriptions s on s.business_id = b.id
              join plans p on p.id = s.plan_id
              left join lateral (select u.display_name, u.login_identifier from business_memberships m
                                   join users u on u.id = m.user_id
                                  where m.business_id = b.id and m.role = 'OWNER' and m.status = 'ACTIVE'
                                  order by m.created_at limit 1) o on true
            """;

    private record Sub(UUID planId, String planCode, SubscriptionFacts facts) {}

    private record PlanRow(UUID id, String code, String name, Integer maxShops) {}

    private final PlatformAdmins admins;
    private final SubscriptionService subscriptions;
    private final JdbcTemplate jdbc;
    private final JsonText json;
    private final BusinessRepository businesses;
    private final BusinessMembershipRepository memberships;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final LoginThrottle throttle;

    // ------------------------------------------------------------------------------------------ reading

    /** Every client, those waiting for approval first. */
    @Transactional(readOnly = true)
    public List<ClientSummary> clients(UUID actorId) {
        admins.requireAdmin(actorId);
        LocalDate today = subscriptions.today();
        int grace = subscriptions.graceDays();
        return jdbc.query(SUMMARY, (rs, i) -> summary(rs, today, grace)).stream()
                .sorted(Comparator.comparing((ClientSummary c) -> c.state() != SubscriptionState.PENDING)
                        .thenComparing(c -> c.name().toLowerCase(Locale.ROOT)))
                .toList();
    }

    @Transactional(readOnly = true)
    public ClientDetail client(UUID actorId, UUID businessId) {
        admins.requireAdmin(actorId);
        LocalDate today = subscriptions.today();
        int grace = subscriptions.graceDays();
        List<ClientSummary> found = jdbc.query(SUMMARY + " where b.id = ?", (rs, i) -> summary(rs, today, grace), businessId);
        if (found.isEmpty()) {
            throw notFound();
        }
        Map<String, Object> extra = jdbc.queryForMap(
                "select notes, approved_at from business_subscriptions where business_id = ?", businessId);
        List<PlatformViews.Owner> owners = jdbc.query("""
                select u.id, u.display_name, u.login_identifier, u.status, u.must_change_password
                  from business_memberships m join users u on u.id = m.user_id
                 where m.business_id = ? and m.role = 'OWNER' and m.status = 'ACTIVE' order by m.created_at""",
                (rs, i) -> new PlatformViews.Owner(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3),
                        "ACTIVE".equals(rs.getString(4)), rs.getBoolean(5)), businessId);
        List<PlatformViews.ShopRef> shops = jdbc.query(
                "select id, name, status from shops where business_id = ? order by name",
                (rs, i) -> new PlatformViews.ShopRef(rs.getObject(1, UUID.class), rs.getString(2),
                        "ACTIVE".equals(rs.getString(3))), businessId);
        List<PlatformViews.Payment> payments = jdbc.query("""
                select p.id, p.amount_minor, p.method, p.reference, p.period_from, p.period_to, p.note,
                       u.display_name, p.created_at
                  from subscription_payments p join users u on u.id = p.recorded_by
                 where p.business_id = ? order by p.period_from desc, p.created_at desc""",
                (rs, i) -> new PlatformViews.Payment(rs.getObject(1, UUID.class), rs.getLong(2), rs.getString(3),
                        rs.getString(4), rs.getObject(5, LocalDate.class), rs.getObject(6, LocalDate.class),
                        rs.getString(7), rs.getString(8), instant(rs, 9)), businessId);
        Object approvedAt = extra.get("approved_at");
        return new ClientDetail(found.get(0), (String) extra.get("notes"),
                approvedAt == null ? null : toInstant(approvedAt), owners, shops, payments);
    }

    // ----------------------------------------------------------------------------------------- creating

    /** A client onboarded by hand: approved at once, trial starting today, owner on a temporary password. */
    @Transactional
    public ClientDetail createClient(UUID actorId, PlatformRequests.CreateClient request) {
        admins.requireAdmin(actorId);
        String phone = PhoneNumbers.normalise(request.ownerPhone());
        String ownerName = request.ownerName().trim();
        policy.check(request.temporaryPassword(), ownerName, phone);
        PlanRow plan = activePlan(request.planCode());
        if (users.existsByLoginIdentifier(phone)) {
            throw ApiException.conflict("PHONE_TAKEN", "That phone number already has an account.");
        }
        int trialDays = request.trialDays() == null ? subscriptions.trialDays() : request.trialDays();
        boolean billingExempt = Boolean.TRUE.equals(request.billingExempt());
        LocalDate trialEnds = subscriptions.today().plusDays(trialDays);

        // flushed one by one: the database trigger creates the subscription row on the business insert
        Business business = businesses.saveAndFlush(new Business(request.businessName().trim()));
        User owner = new User(ownerName, phone, encoder.encode(request.temporaryPassword()));
        owner.requirePasswordChange();
        users.saveAndFlush(owner);
        memberships.saveAndFlush(new BusinessMembership(business.getId(), owner.getId(), Role.OWNER));
        jdbc.update("""
                update business_subscriptions set plan_id = ?, signup_source = 'ADMIN', approved_at = now(),
                       trial_ends_on = ?, billing_exempt = ?, state_override = null, updated_at = now()
                 where business_id = ?""", plan.id(), trialEnds, billingExempt, business.getId());

        event(actorId, business.getId(), PlatformEventKind.CLIENT_CREATED, details("name", business.getName(),
                "owner", ownerName, "plan", plan.code(), "trialEndsOn", trialEnds, "billingExempt", billingExempt));
        return client(actorId, business.getId());
    }

    // -------------------------------------------------------------------------------------- the lifecycle

    /** A signup that was waiting: its trial starts today, at the current default length. */
    @Transactional
    public ClientDetail approve(UUID actorId, UUID businessId) {
        admins.requireAdmin(actorId);
        Sub sub = lock(businessId);
        if (!"PENDING".equals(sub.facts().stateOverride())) {
            throw ApiException.conflict("NOT_PENDING", "This client is not waiting for approval.");
        }
        LocalDate trialEnds = subscriptions.today().plusDays(subscriptions.trialDays());
        jdbc.update("""
                update business_subscriptions set state_override = null, approved_at = now(), trial_ends_on = ?,
                       updated_at = now() where business_id = ?""", trialEnds, businessId);
        event(actorId, businessId, PlatformEventKind.CLIENT_APPROVED, details("trialEndsOn", trialEnds));
        return client(actorId, businessId);
    }

    /**
     * A signup you turn down: a made-up shop, or someone else's phone number. The client is cancelled and its owner
     * switched off, and the owner's phone number is set free (login names must be unique), so the real person
     * behind that number can still sign up. The number stays in the history. An owner who belongs anywhere else is
     * never touched.
     */
    @Transactional
    public ClientDetail decline(UUID actorId, UUID businessId, String reason) {
        admins.requireAdmin(actorId);
        Sub sub = lock(businessId);
        if (!"PENDING".equals(sub.facts().stateOverride())) {
            throw ApiException.conflict("NOT_PENDING", "This client is not waiting for approval.");
        }
        List<Map<String, Object>> owners = jdbc.queryForList("""
                select u.id, u.display_name, u.login_identifier from business_memberships m join users u on u.id = m.user_id
                 where m.business_id = ? and m.role = 'OWNER' and m.status = 'ACTIVE' order by m.created_at""", businessId);
        List<String> freed = new ArrayList<>();
        for (Map<String, Object> row : owners) {
            UUID ownerId = (UUID) row.get("id");
            boolean elsewhere = admins.isAdmin(ownerId) || Boolean.TRUE.equals(jdbc.queryForObject("""
                    select exists (select 1 from business_memberships where user_id = ? and business_id <> ?)
                        or exists (select 1 from shop_memberships where user_id = ?)""",
                    Boolean.class, ownerId, businessId, ownerId));
            if (elsewhere) {
                continue;
            }
            // "declined-" and part of the user's own id: unique, never a phone number, and nobody can sign in as it
            jdbc.update("""
                    update users set login_identifier = ?, status = 'INACTIVE', session_version = session_version + 1
                     where id = ?""", "declined-" + ownerId.toString().replace("-", "").substring(0, 24), ownerId);
            jdbc.update("update business_memberships set status = 'INACTIVE' where business_id = ? and user_id = ?",
                    businessId, ownerId);
            freed.add((String) row.get("login_identifier"));
        }
        jdbc.update("update business_subscriptions set state_override = 'CANCELLED', updated_at = now() where business_id = ?",
                businessId);
        event(actorId, businessId, PlatformEventKind.CLIENT_DECLINED, details("reason", reason.trim(),
                "owners", owners.stream().map(r -> r.get("display_name")).toList(), "phonesFreed", freed));
        return client(actorId, businessId);
    }

    /** How many signups are waiting for you, for the console's tab. */
    @Transactional(readOnly = true)
    public int waitingCount(UUID actorId) {
        admins.requireAdmin(actorId);
        Integer count = jdbc.queryForObject(
                "select count(*) from business_subscriptions where state_override = 'PENDING'", Integer.class);
        return count == null ? 0 : count;
    }

    /** Refused when the client already has more shops than the new plan allows. */
    @Transactional
    public ClientDetail changePlan(UUID actorId, UUID businessId, String planCode) {
        admins.requireAdmin(actorId);
        Sub sub = lock(businessId);
        PlanRow plan = activePlan(planCode);
        if (!plan.id().equals(sub.planId())) {
            int shops = subscriptions.activeShops(businessId);
            if (plan.maxShops() != null && shops > plan.maxShops()) {
                throw ApiException.conflict("PLAN_TOO_SMALL", "This client has %d shops and the %s plan allows %d."
                        .formatted(shops, plan.name(), plan.maxShops()));
            }
            jdbc.update("update business_subscriptions set plan_id = ?, updated_at = now() where business_id = ?",
                    plan.id(), businessId);
            event(actorId, businessId, PlatformEventKind.PLAN_CHANGED, details("from", sub.planCode(), "to", plan.code()));
        }
        return client(actorId, businessId);
    }

    /** Adds days to a running trial, or gives a new one from today when the old one is over. */
    @Transactional
    public ClientDetail extendTrial(UUID actorId, UUID businessId, int days) {
        admins.requireAdmin(actorId);
        Sub sub = lock(businessId);
        LocalDate today = subscriptions.today();
        LocalDate old = sub.facts().trialEndsOn();
        LocalDate base = old != null && !old.isBefore(today) ? old : today;
        LocalDate trialEnds = base.plusDays(days);
        jdbc.update("update business_subscriptions set trial_ends_on = ?, updated_at = now() where business_id = ?",
                trialEnds, businessId);
        event(actorId, businessId, PlatformEventKind.TRIAL_EXTENDED, details("from", old, "to", trialEnds, "days", days));
        return client(actorId, businessId);
    }

    /**
     * The paid time starts the day after the client's cover (trial or earlier payment) ends, so paying early loses
     * nothing and paying during grace pays for the grace days used. A client already read-only starts from today.
     */
    @Transactional
    public ClientDetail recordPayment(UUID actorId, UUID businessId, PlatformRequests.RecordPayment request) {
        admins.requireAdmin(actorId);
        Sub sub = lock(businessId);
        String method = request.method();
        String reference = request.reference() == null || request.reference().isBlank() ? null : request.reference().trim();
        if ("MPESA".equals(method)) {
            if (reference == null || reference.length() < 8) {
                throw ApiException.badRequest("MPESA_CODE_REQUIRED", "Enter the M-Pesa transaction code from the payment message.");
            }
            reference = reference.toUpperCase(Locale.ROOT);
            if (Boolean.TRUE.equals(jdbc.queryForObject("select exists (select 1 from subscription_payments "
                    + "where method = 'MPESA' and upper(btrim(reference)) = ?)", Boolean.class, reference))) {
                throw ApiException.conflict("MPESA_CODE_USED", "That M-Pesa code has already been recorded.");
            }
        }
        LocalDate today = subscriptions.today();
        LocalDate covered = SubscriptionPolicy.coveredUntil(sub.facts());
        boolean stillCovered = covered != null && !covered.isBefore(today.minusDays(Math.max(subscriptions.graceDays(), 0)));
        LocalDate from = stillCovered ? covered.plusDays(1) : today;
        LocalDate to = from.plusMonths(request.months()).minusDays(1);

        jdbc.update("""
                insert into subscription_payments (business_id, amount_minor, method, reference, period_from, period_to,
                                                   note, recorded_by) values (?,?,?,?,?,?,?,?)""",
                businessId, request.amountMinor(), method, reference, from, to,
                request.note() == null || request.note().isBlank() ? null : request.note().trim(), actorId);
        jdbc.update("update business_subscriptions set paid_until = ?, updated_at = now() where business_id = ?", to, businessId);
        event(actorId, businessId, PlatformEventKind.PAYMENT_RECORDED, details("amountMinor", request.amountMinor(),
                "method", method, "reference", reference, "periodFrom", from, "periodTo", to));
        return client(actorId, businessId);
    }

    @Transactional
    public ClientDetail suspend(UUID actorId, UUID businessId, String reason) {
        return switchOff(actorId, businessId, "SUSPENDED", PlatformEventKind.CLIENT_SUSPENDED, reason);
    }

    @Transactional
    public ClientDetail cancel(UUID actorId, UUID businessId, String reason) {
        return switchOff(actorId, businessId, "CANCELLED", PlatformEventKind.CLIENT_CANCELLED, reason);
    }

    /** Lifts a suspension or cancellation. The dates then decide again: a lapsed client comes back read-only. */
    @Transactional
    public ClientDetail reactivate(UUID actorId, UUID businessId) {
        admins.requireAdmin(actorId);
        Sub sub = lock(businessId);
        String override = sub.facts().stateOverride();
        if (!"SUSPENDED".equals(override) && !"CANCELLED".equals(override)) {
            throw ApiException.conflict("NOT_SWITCHED_OFF", "This client is not suspended or cancelled.");
        }
        // a declined signup has no owner left who can sign in
        Boolean hasOwner = jdbc.queryForObject("select exists (select 1 from business_memberships m join users u "
                + "on u.id = m.user_id where m.business_id = ? and m.role = 'OWNER' and m.status = 'ACTIVE' "
                + "and u.status = 'ACTIVE')", Boolean.class, businessId);
        if (!Boolean.TRUE.equals(hasOwner)) {
            throw ApiException.conflict("NO_OWNER", "Nobody can sign in to this client, so there is nothing to switch on. "
                    + "A declined signup can sign up again.");
        }
        jdbc.update("update business_subscriptions set state_override = null, updated_at = now() where business_id = ?",
                businessId);
        event(actorId, businessId, PlatformEventKind.CLIENT_REACTIVATED, details("from", override));
        return client(actorId, businessId);
    }

    /** A temporary password for a client's owner: every session of theirs ends and they must choose their own. */
    @Transactional
    public ClientDetail resetOwnerPassword(UUID actorId, UUID businessId, UUID ownerId, String newPassword) {
        admins.requireAdmin(actorId);
        lock(businessId);
        if (!memberships.existsByBusinessIdAndUserIdAndRoleAndStatus(businessId, ownerId, Role.OWNER, RecordStatus.ACTIVE)) {
            throw ApiException.notFound("OWNER_NOT_FOUND", "No such owner in this client.");
        }
        if (admins.isAdmin(ownerId)) {
            throw ApiException.forbidden("ADMIN_PASSWORD", "A platform admin changes their own password.");
        }
        User owner = users.findForUpdate(ownerId).orElseThrow(PlatformService::notFound);
        policy.check(newPassword, owner.getDisplayName(), owner.getLoginIdentifier());
        owner.resetPassword(encoder.encode(newPassword));
        users.flush();                                          // the session guard reads the version through JDBC
        throttle.clear(owner.getLoginIdentifier());
        event(actorId, businessId, PlatformEventKind.OWNER_PASSWORD_RESET, details("owner", owner.getDisplayName()));
        return client(actorId, businessId);
    }

    @Transactional
    public ClientDetail setNotes(UUID actorId, UUID businessId, String notes) {
        admins.requireAdmin(actorId);
        lock(businessId);
        String value = notes == null || notes.isBlank() ? null : notes.trim();
        jdbc.update("update business_subscriptions set notes = ?, updated_at = now() where business_id = ?", value, businessId);
        event(actorId, businessId, PlatformEventKind.NOTE_CHANGED, details("notes", value));
        return client(actorId, businessId);
    }

    // ------------------------------------------------------------------------------- plans and settings

    @Transactional(readOnly = true)
    public List<PlatformViews.Plan> plans(UUID actorId) {
        admins.requireAdmin(actorId);
        return jdbc.query("""
                select p.code, p.name, p.max_shops, p.monthly_price_minor, p.active, p.sort_order,
                       (select count(*) from business_subscriptions s where s.plan_id = p.id) as clients
                  from plans p order by p.sort_order, p.code""",
                (rs, i) -> new PlatformViews.Plan(rs.getString(1), rs.getString(2), (Integer) rs.getObject(3),
                        (Long) rs.getObject(4), rs.getBoolean(5), rs.getInt(6), rs.getInt(7)));
    }

    /** A plan's limit cannot drop below what a client on it already has. A retired plan stays with its clients. */
    @Transactional
    public List<PlatformViews.Plan> updatePlan(UUID actorId, String code, PlatformRequests.UpdatePlan request) {
        admins.requireAdmin(actorId);
        List<Map<String, Object>> rows = jdbc.queryForList("select id, name, max_shops, monthly_price_minor, active "
                + "from plans where code = ? for update", code);
        if (rows.isEmpty()) {
            throw ApiException.notFound("PLAN_NOT_FOUND", "There is no such plan.");
        }
        Map<String, Object> before = rows.get(0);
        if (request.maxShops() != null) {
            Integer over = jdbc.queryForObject("""
                    select count(*) from business_subscriptions s where s.plan_id = ?
                       and (select count(*) from shops sh where sh.business_id = s.business_id and sh.status = 'ACTIVE') > ?""",
                    Integer.class, before.get("id"), request.maxShops());
            if (over != null && over > 0) {
                throw ApiException.conflict("PLAN_IN_USE", "%d %s on this plan already %s more shops than that."
                        .formatted(over, over == 1 ? "client" : "clients", over == 1 ? "has" : "have"));
            }
        }
        jdbc.update("update plans set name = ?, max_shops = ?, monthly_price_minor = ?, active = ? where code = ?",
                request.name().trim(), request.maxShops(), request.monthlyPriceMinor(), request.active(), code);
        event(actorId, null, PlatformEventKind.PLAN_EDITED, details("plan", code,
                "before", details("name", before.get("name"), "maxShops", before.get("max_shops"),
                        "monthlyPriceMinor", before.get("monthly_price_minor"), "active", before.get("active")),
                "after", details("name", request.name().trim(), "maxShops", request.maxShops(),
                        "monthlyPriceMinor", request.monthlyPriceMinor(), "active", request.active())));
        return plans(actorId);
    }

    @Transactional(readOnly = true)
    public Map<String, String> settings(UUID actorId) {
        admins.requireAdmin(actorId);
        Map<String, String> result = new LinkedHashMap<>();
        jdbc.query("select key, value from platform_settings order by key", rs -> {
            result.put(rs.getString(1), rs.getString(2));
        });
        return result;
    }

    @Transactional
    public Map<String, String> updateSetting(UUID actorId, String key, String rawValue) {
        admins.requireAdmin(actorId);
        String value = rawValue.trim();
        switch (key) {
            case "trial_days" -> requireWholeNumber(value, 0, 90, "The trial");
            case "grace_days" -> requireWholeNumber(value, 0, 30, "Grace");
            case "require_approval" -> {
                if (!value.equals("true") && !value.equals("false")) {
                    throw ApiException.badRequest("INVALID_SETTING", "Use true or false.");
                }
            }
            default -> throw ApiException.notFound("SETTING_NOT_FOUND", "There is no such setting.");
        }
        String old = jdbc.queryForObject("select value from platform_settings where key = ? for update", String.class, key);
        if (!value.equals(old)) {
            jdbc.update("update platform_settings set value = ?, updated_at = now() where key = ?", value, key);
            event(actorId, null, PlatformEventKind.SETTING_CHANGED, details("setting", key, "from", old, "to", value));
        }
        return settings(actorId);
    }

    // ----------------------------------------------------------------------------------------- history

    @Transactional(readOnly = true)
    public List<PlatformViews.Event> events(UUID actorId, UUID businessId, int limit) {
        admins.requireAdmin(actorId);
        int rows = Math.max(1, Math.min(limit, 200));
        String sql = """
                select e.seq, e.kind, e.business_id, b.name, u.display_name, e.details::text, e.created_at
                  from platform_events e join users u on u.id = e.actor_id
                  left join businesses b on b.id = e.business_id
                """ + (businessId == null ? "" : " where e.business_id = ?") + " order by e.seq desc limit " + rows;
        Object[] args = businessId == null ? new Object[0] : new Object[]{businessId};
        return jdbc.query(sql, (rs, i) -> new PlatformViews.Event(rs.getLong(1), rs.getString(2),
                rs.getObject(3, UUID.class), rs.getString(4), rs.getString(5), json.readMap(rs.getString(6)),
                instant(rs, 7)), args);
    }

    // ------------------------------------------------------------------------------------------ helpers

    private ClientDetail switchOff(UUID actorId, UUID businessId, String override, PlatformEventKind kind, String reason) {
        admins.requireAdmin(actorId);
        Sub sub = lock(businessId);
        if (!override.equals(sub.facts().stateOverride())) {
            jdbc.update("update business_subscriptions set state_override = ?, updated_at = now() where business_id = ?",
                    override, businessId);
            event(actorId, businessId, kind, details("reason", reason.trim(), "from",
                    SubscriptionPolicy.stateOf(sub.facts(), subscriptions.today(), subscriptions.graceDays()).name()));
        }
        return client(actorId, businessId);
    }

    /** The client's subscription row, locked until the end of the transaction. */
    private Sub lock(UUID businessId) {
        List<Sub> rows = jdbc.query("""
                select s.plan_id, p.code, s.billing_exempt, s.state_override, s.trial_ends_on, s.paid_until
                  from business_subscriptions s join plans p on p.id = s.plan_id
                 where s.business_id = ? for update of s""",
                (rs, i) -> new Sub(rs.getObject(1, UUID.class), rs.getString(2), new SubscriptionFacts(rs.getBoolean(3),
                        rs.getString(4), rs.getObject(5, LocalDate.class), rs.getObject(6, LocalDate.class))), businessId);
        if (rows.isEmpty()) {
            throw notFound();
        }
        return rows.get(0);
    }

    private PlanRow activePlan(String code) {
        List<PlanRow> rows = jdbc.query("select id, code, name, max_shops from plans where code = ? and active",
                (rs, i) -> new PlanRow(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3),
                        (Integer) rs.getObject(4)), code == null ? "" : code.trim().toUpperCase(Locale.ROOT));
        if (rows.isEmpty()) {
            throw ApiException.badRequest("UNKNOWN_PLAN", "There is no such plan to choose.");
        }
        return rows.get(0);
    }

    private void event(UUID actorId, UUID businessId, PlatformEventKind kind, Map<String, Object> details) {
        jdbc.update("insert into platform_events (actor_id, business_id, kind, details) values (?,?,?,?::jsonb)",
                actorId, businessId, kind.name(), json.write(details));
    }

    /** Dates go into the history as ISO text, so the history reads the same whatever the JSON settings are. */
    private static Map<String, Object> details(Object... keyValues) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            Object value = keyValues[i + 1];
            result.put((String) keyValues[i], value instanceof LocalDate date ? date.toString() : value);
        }
        return result;
    }

    private static void requireWholeNumber(String value, int min, int max, String what) {
        try {
            int number = Integer.parseInt(value);
            if (number >= min && number <= max) {
                return;
            }
        } catch (NumberFormatException ignored) {
            // falls through to the refusal
        }
        throw ApiException.badRequest("INVALID_SETTING", "%s must be a whole number of days from %d to %d."
                .formatted(what, min, max));
    }

    private static ClientSummary summary(ResultSet rs, LocalDate today, int grace) throws SQLException {
        SubscriptionFacts facts = new SubscriptionFacts(rs.getBoolean("billing_exempt"), rs.getString("state_override"),
                rs.getObject("trial_ends_on", LocalDate.class), rs.getObject("paid_until", LocalDate.class));
        return new ClientSummary(rs.getObject("id", UUID.class), rs.getString("name"),
                "ACTIVE".equals(rs.getString("status")), rs.getString("owner_name"), rs.getString("owner_phone"),
                rs.getString("code"), rs.getString("plan_name"), (Integer) rs.getObject("max_shops"),
                rs.getInt("shop_count"), SubscriptionPolicy.stateOf(facts, today, grace), facts.trialEndsOn(),
                facts.paidUntil(), SubscriptionPolicy.daysLeft(facts, today, grace), facts.billingExempt(),
                rs.getString("signup_source"), instant(rs, "created_at"));
    }

    private static Instant instant(ResultSet rs, int column) throws SQLException {
        return rs.getObject(column, OffsetDateTime.class).toInstant();
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, OffsetDateTime.class).toInstant();
    }

    private static Instant toInstant(Object value) {
        if (value instanceof OffsetDateTime odt) return odt.toInstant();
        if (value instanceof java.sql.Timestamp ts) return ts.toInstant();
        if (value instanceof Instant instant) return instant;
        throw new IllegalStateException("Unexpected timestamp type " + value.getClass());
    }

    private static ApiException notFound() {
        return ApiException.notFound("CLIENT_NOT_FOUND", "There is no such client.");
    }
}

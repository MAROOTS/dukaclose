package com.dukaclose.api.platform;

import com.dukaclose.api.auth.AppUserDetails;
import com.dukaclose.api.auth.AppUserDetailsService;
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
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A shop owner signing up by themselves, from close.digiduka.co.ke/signup. Makes the same three things the console
 * makes (a business, its owner, the membership between them) and then either waits for the platform owner (the
 * require_approval setting, on by default) or starts the free trial at once. Nobody is signed in when this runs, so
 * it limits itself: a few signups per address a day, and no new ones while too many are already waiting.
 */
@Service
@RequiredArgsConstructor
public class SignupService {

    /** The date on the terms and privacy pages at digiduka.co.ke. Change it whenever they change. */
    public static final String TERMS_VERSION = "2026-12-21";
    /** Signups one address may make in a day. Many phones share one address on mobile data, so not too few. */
    public static final int MAX_PER_ADDRESS = 5;
    public static final Duration ADDRESS_WINDOW = Duration.ofDays(1);
    /** More waiting than this means something is wrong: signups stop until you have worked through them. */
    public static final int MAX_WAITING = 100;

    /** What the signup page shows before anyone has typed: plans without prices, and what happens next. */
    public record Options(List<PlanChoice> plans, boolean approvalRequired, int trialDays, String termsVersion) {}

    public record PlanChoice(String code, String name, Integer maxShops) {}

    public record Signup(
            @NotBlank @Size(max = 150) String businessName,
            @NotBlank @Size(max = 120) String ownerName,
            @NotBlank @Size(max = 20) String phone,
            @NotBlank @Size(max = 72) String password,
            @NotBlank @Size(max = 20) String planCode,
            boolean acceptTerms) {}

    private final SubscriptionService subscriptions;
    private final JdbcTemplate jdbc;
    private final JsonText json;
    private final BusinessRepository businesses;
    private final BusinessMembershipRepository memberships;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final AppUserDetailsService userDetails;
    private final Clock systemClock;

    @Transactional(readOnly = true)
    public Options options() {
        return new Options(plans(), subscriptions.approvalRequired(), subscriptions.trialDays(), TERMS_VERSION);
    }

    /** Returns the new owner, ready to be signed in. */
    @Transactional
    public AppUserDetails signup(Signup request, String ip) {
        if (!request.acceptTerms()) {
            throw ApiException.badRequest("TERMS_NOT_ACCEPTED", "Tick the box to accept the terms and the privacy policy.");
        }
        String businessName = request.businessName().trim();
        String ownerName = request.ownerName().trim();
        String phone = PhoneNumbers.normalise(request.phone());
        policy.check(request.password(), ownerName, phone);
        PlanChoice plan = plans().stream()
                .filter(p -> p.code().equals(request.planCode().trim().toUpperCase(Locale.ROOT)))
                .findFirst()
                .orElseThrow(() -> ApiException.badRequest("UNKNOWN_PLAN", "Choose one of the plans shown."));
        requireRoom(ip);
        if (users.existsByLoginIdentifier(phone)) {
            throw phoneTaken();
        }

        boolean waits = subscriptions.approvalRequired();
        LocalDate today = subscriptions.today();

        // flushed one by one: the database trigger creates the subscription row on the business insert
        Business business = businesses.saveAndFlush(new Business(businessName));
        User owner = new User(ownerName, phone, encoder.encode(request.password()));
        try {
            users.saveAndFlush(owner);
        } catch (DataIntegrityViolationException e) {
            throw phoneTaken();                                 // the same number, signing up twice at once
        }
        memberships.saveAndFlush(new BusinessMembership(business.getId(), owner.getId(), Role.OWNER));
        if (waits) {
            jdbc.update("""
                    update business_subscriptions set plan_id = (select id from plans where code = ?), signup_source = 'SELF',
                           state_override = 'PENDING', trial_ends_on = null, approved_at = null, updated_at = now()
                     where business_id = ?""", plan.code(), business.getId());
        } else {
            jdbc.update("""
                    update business_subscriptions set plan_id = (select id from plans where code = ?), signup_source = 'SELF',
                           state_override = null, trial_ends_on = ?, approved_at = now(), updated_at = now()
                     where business_id = ?""", plan.code(), today.plusDays(subscriptions.trialDays()), business.getId());
        }
        jdbc.update("insert into signup_attempts (ip, created_at) values (?, ?)", clip(ip),
                OffsetDateTime.ofInstant(Instant.now(systemClock), ZoneOffset.UTC));

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("name", businessName);
        details.put("owner", ownerName);
        details.put("plan", plan.code());
        details.put("termsVersion", TERMS_VERSION);
        details.put("waitsForApproval", waits);
        jdbc.update("insert into platform_events (actor_id, business_id, kind, details) values (?,?,?,?::jsonb)",
                owner.getId(), business.getId(), PlatformEventKind.CLIENT_SIGNED_UP.name(), json.write(details));

        return userDetails.toPrincipal(owner);
    }

    private List<PlanChoice> plans() {
        return jdbc.query("select code, name, max_shops from plans where active order by sort_order, code",
                (rs, i) -> new PlanChoice(rs.getString(1), rs.getString(2), (Integer) rs.getObject(3)));
    }

    private void requireRoom(String ip) {
        OffsetDateTime since = OffsetDateTime.ofInstant(Instant.now(systemClock).minus(ADDRESS_WINDOW), ZoneOffset.UTC);
        Integer fromHere = jdbc.queryForObject(
                "select count(*) from signup_attempts where ip = ? and created_at > ?", Integer.class, clip(ip), since);
        if (fromHere != null && fromHere >= MAX_PER_ADDRESS) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_SIGNUPS",
                    "Several accounts were already made from this connection today. Try again tomorrow, or call us.");
        }
        Integer waiting = jdbc.queryForObject(
                "select count(*) from business_subscriptions where state_override = 'PENDING'", Integer.class);
        if (waiting != null && waiting >= MAX_WAITING) {
            throw ApiException.conflict("SIGNUPS_PAUSED",
                    "Many signups are waiting for us right now. Please call or WhatsApp us and we will set you up.");
        }
    }

    private static ApiException phoneTaken() {
        return ApiException.conflict("PHONE_TAKEN",
                "That phone number already has an account. Sign in instead, or call us if you cannot get in.");
    }

    private static String clip(String ip) {
        String value = ip == null ? "" : ip;
        return value.length() <= 45 ? value : value.substring(0, 45);
    }

    @Scheduled(fixedDelay = 3_600_000)
    void purge() {
        jdbc.update("delete from signup_attempts where created_at < ?",
                OffsetDateTime.ofInstant(Instant.now(systemClock).minus(Duration.ofDays(2)), ZoneOffset.UTC));
    }
}

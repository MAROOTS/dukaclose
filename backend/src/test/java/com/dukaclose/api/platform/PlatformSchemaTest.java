package com.dukaclose.api.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dukaclose.api.auth.User;
import com.dukaclose.api.auth.UserRepository;
import com.dukaclose.api.business.Business;
import com.dukaclose.api.business.BusinessRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** The database's own rules for the platform layer. One refused statement per test: PostgreSQL aborts the transaction on the first. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PlatformSchemaTest {

    @Autowired BusinessRepository businesses;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    UUID bizId, userId;

    @BeforeEach
    void world() {
        Business biz = businesses.save(new Business("Platform Schema"));
        User user = users.save(new User("Platform Owner", "+254700009901", "hash"));
        em.flush();                                           // the new business fires the subscription trigger here
        bizId = biz.getId();
        userId = user.getId();
    }

    private void payment(long amount, String method, String reference) {
        jdbc.update("insert into subscription_payments (business_id, amount_minor, method, reference, period_from, period_to, "
                + "recorded_by) values (?,?,?,?,?,?,?)", bizId, amount, method, reference,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), userId);
    }

    // ---------- what ships in the migration ----------

    @Test
    void theThreePlansAndTheDefaultSettingsAreThere() {
        assertThat(jdbc.queryForList("select code || ':' || coalesce(max_shops::text, 'unlimited') from plans order by sort_order",
                String.class)).containsExactly("STARTER:1", "GROWTH:3", "BUSINESS:unlimited");
        assertThat(jdbc.queryForObject("select value from platform_settings where key = 'trial_days'", String.class)).isEqualTo("14");
        assertThat(jdbc.queryForObject("select value from platform_settings where key = 'grace_days'", String.class)).isEqualTo("7");
        assertThat(jdbc.queryForObject("select value from platform_settings where key = 'require_approval'", String.class)).isEqualTo("true");
    }

    @Test
    void aNewBusinessAlwaysGetsASubscriptionOnTheStarterTrial() {
        var row = jdbc.queryForMap("select p.code, s.billing_exempt, s.signup_source, s.state_override, "
                + "(s.trial_ends_on - current_date) as days from business_subscriptions s join plans p on p.id = s.plan_id "
                + "where s.business_id = ?", bizId);

        assertThat(row.get("code")).isEqualTo("STARTER");
        assertThat(row.get("billing_exempt")).isEqualTo(false);
        assertThat(row.get("signup_source")).isEqualTo("ADMIN");
        assertThat(row.get("state_override")).isNull();
        assertThat(((Number) row.get("days")).intValue()).isEqualTo(14);
    }

    @Test
    void theTrialLengthFollowsTheSetting() {
        jdbc.update("update platform_settings set value = '30' where key = 'trial_days'");
        Business other = businesses.save(new Business("Thirty Day Client"));
        em.flush();

        assertThat(jdbc.queryForObject("select (trial_ends_on - current_date) from business_subscriptions where business_id = ?",
                Integer.class, other.getId())).isEqualTo(30);
    }

    // ---------- the subscription row ----------

    @Test
    void onlyKnownOverridesAreAccepted() {
        assertThatCode(() -> jdbc.update("update business_subscriptions set state_override = 'PENDING' where business_id = ?", bizId))
                .doesNotThrowAnyException();
    }

    @Test
    void anUnknownOverrideIsRefused() {
        assertThatThrownBy(() -> jdbc.update("update business_subscriptions set state_override = 'BANNED' where business_id = ?", bizId))
                .hasMessageContaining("ck_bs_override");
    }

    @Test
    void anUnknownSignupSourceIsRefused() {
        assertThatThrownBy(() -> jdbc.update("update business_subscriptions set signup_source = 'WEB' where business_id = ?", bizId))
                .hasMessageContaining("ck_bs_source");
    }

    @Test
    void aPlanCannotAllowZeroShops() {
        assertThatThrownBy(() -> jdbc.update("update plans set max_shops = 0 where code = 'STARTER'"))
                .hasMessageContaining("ck_plans_max_shops");
    }

    @Test
    void aPlanPriceCannotBeNegative() {
        assertThatThrownBy(() -> jdbc.update("update plans set monthly_price_minor = -5 where code = 'STARTER'"))
                .hasMessageContaining("ck_plans_price");
    }

    // ---------- payments ----------

    @Test
    void properPaymentsAreAccepted() {
        assertThatCode(() -> {
            payment(100000, "MPESA", "SJK1AB2CDE");
            payment(100000, "CASH", null);                    // cash needs no reference
            payment(100000, "BANK", "TRF-77");
        }).doesNotThrowAnyException();
    }

    @Test
    void anMpesaPaymentNeedsItsTransactionCode() {
        assertThatThrownBy(() -> payment(100000, "MPESA", null)).hasMessageContaining("ck_sp_reference");
    }

    @Test
    void aShortMpesaCodeIsRefused() {
        assertThatThrownBy(() -> payment(100000, "MPESA", "ABC")).hasMessageContaining("ck_sp_reference");
    }

    @Test
    void theSameMpesaCodeCannotPayTwiceHoweverItIsSpelt() {
        payment(100000, "MPESA", "SJK1AB2CDE");

        assertThatThrownBy(() -> payment(100000, "MPESA", "  sjk1ab2cde ")).hasMessageContaining("uq_sp_mpesa_reference");
    }

    @Test
    void aPaymentMustBeForARealAmount() {
        assertThatThrownBy(() -> payment(0, "CASH", null)).hasMessageContaining("ck_sp_amount");
    }

    @Test
    void anUnknownPaymentMethodIsRefused() {
        assertThatThrownBy(() -> payment(100, "CARD", null)).hasMessageContaining("ck_sp_method");
    }

    @Test
    void aPaymentPeriodCannotEndBeforeItStarts() {
        assertThatThrownBy(() -> jdbc.update("insert into subscription_payments (business_id, amount_minor, method, period_from, "
                + "period_to, recorded_by) values (?,?,?,?,?,?)", bizId, 100, "CASH",
                LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 1), userId)).hasMessageContaining("ck_sp_period");
    }

    @Test
    void paymentsCannotBeEdited() {
        payment(100000, "CASH", null);

        assertThatThrownBy(() -> jdbc.update("update subscription_payments set amount_minor = 1")).hasMessageContaining("append-only");
    }

    @Test
    void paymentsCannotBeDeleted() {
        payment(100000, "CASH", null);

        assertThatThrownBy(() -> jdbc.update("delete from subscription_payments")).hasMessageContaining("append-only");
    }

    // ---------- the platform's own history and its admins ----------

    @Test
    void aKnownKindOfPlatformEventIsRecorded() {
        assertThatCode(() -> jdbc.update("insert into platform_events (actor_id, business_id, kind, details) "
                + "values (?,?,?,?::jsonb)", userId, bizId, "PAYMENT_RECORDED", "{\"amountMinor\":100000}")).doesNotThrowAnyException();
    }

    @Test
    void anUnknownKindOfPlatformEventIsRefused() {
        assertThatThrownBy(() -> jdbc.update("insert into platform_events (actor_id, kind) values (?,?)", userId, "HACKED"))
                .hasMessageContaining("ck_pe_kind");
    }

    @Test
    void platformEventDetailsMustBeAnObject() {
        assertThatThrownBy(() -> jdbc.update("insert into platform_events (actor_id, kind, details) values (?,?,?::jsonb)",
                userId, "NOTE_CHANGED", "[1]")).hasMessageContaining("ck_pe_details");
    }

    @Test
    void platformEventsCannotBeEdited() {
        jdbc.update("insert into platform_events (actor_id, kind) values (?,?)", userId, "NOTE_CHANGED");

        assertThatThrownBy(() -> jdbc.update("update platform_events set kind = 'PLAN_EDITED'")).hasMessageContaining("append-only");
    }

    @Test
    void aPlatformAdminMustBeARealUserAndOnlyOnce() {
        jdbc.update("insert into platform_admins (user_id) values (?)", userId);

        assertThat(jdbc.queryForList("select user_id from platform_admins", UUID.class)).containsExactly(userId);
        assertThatThrownBy(() -> jdbc.update("insert into platform_admins (user_id) values (?)", userId))
                .hasMessageContaining("platform_admins");
    }

    @Test
    void anAdminRowForAMadeUpUserIsRefused() {
        assertThatThrownBy(() -> jdbc.update("insert into platform_admins (user_id) values (?)", UUID.randomUUID()))
                .hasMessageContaining("platform_admins");
    }

    @Test
    void theListOfPlanCodesIsStable() {
        List<String> codes = jdbc.queryForList("select code from plans order by sort_order", String.class);
        assertThat(codes).containsExactly("STARTER", "GROWTH", "BUSINESS");
    }
}

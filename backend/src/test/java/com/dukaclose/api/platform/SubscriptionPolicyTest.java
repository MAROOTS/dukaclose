package com.dukaclose.api.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SubscriptionPolicyTest {

    static final LocalDate DAY = LocalDate.of(2026, 12, 20);
    static final int GRACE = 7;

    private SubscriptionState state(SubscriptionFacts f, LocalDate today) {
        return SubscriptionPolicy.stateOf(f, today, GRACE);
    }

    private SubscriptionFacts trial(LocalDate ends) { return new SubscriptionFacts(false, null, ends, null); }
    private SubscriptionFacts paid(LocalDate until) { return new SubscriptionFacts(false, null, null, until); }

    // ---------- the trial ----------

    @Test
    void aTrialRunsThroughItsLastDayThenGraceThenReadOnly() {
        SubscriptionFacts f = trial(DAY);
        assertThat(state(f, DAY.minusDays(10))).isEqualTo(SubscriptionState.TRIAL);
        assertThat(state(f, DAY)).isEqualTo(SubscriptionState.TRIAL);                    // the last day still counts
        assertThat(state(f, DAY.plusDays(1))).isEqualTo(SubscriptionState.GRACE);
        assertThat(state(f, DAY.plusDays(7))).isEqualTo(SubscriptionState.GRACE);        // the 7th day late is the last of grace
        assertThat(state(f, DAY.plusDays(8))).isEqualTo(SubscriptionState.READ_ONLY);
        assertThat(state(f, DAY.plusDays(400))).isEqualTo(SubscriptionState.READ_ONLY);
    }

    // ---------- paying ----------

    @Test
    void paidTimeIsActiveThroughItsLastDayThenLapses() {
        SubscriptionFacts f = paid(DAY);
        assertThat(state(f, DAY)).isEqualTo(SubscriptionState.ACTIVE);
        assertThat(state(f, DAY.plusDays(1))).isEqualTo(SubscriptionState.GRACE);
        assertThat(state(f, DAY.plusDays(8))).isEqualTo(SubscriptionState.READ_ONLY);
    }

    @Test
    void paymentBeatsTheTrialWhilstItLasts() {
        SubscriptionFacts f = new SubscriptionFacts(false, null, DAY.plusDays(30), DAY.plusDays(5));
        assertThat(state(f, DAY)).isEqualTo(SubscriptionState.ACTIVE);
        assertThat(state(f, DAY.plusDays(6))).isEqualTo(SubscriptionState.TRIAL);         // paid time ended, trial is longer
    }

    @Test
    void graceCountsFromTheLatestCoveredDayWhicheverKindItWas() {
        SubscriptionFacts f = new SubscriptionFacts(false, null, DAY.minusDays(40), DAY.minusDays(3));
        assertThat(state(f, DAY)).isEqualTo(SubscriptionState.GRACE);                     // 3 days after the payment ran out
        assertThat(SubscriptionPolicy.coveredUntil(f)).isEqualTo(DAY.minusDays(3));
    }

    @Test
    void aClientWithNoDatesAtAllIsReadOnlyNotSwitchedOff() {
        assertThat(state(new SubscriptionFacts(false, null, null, null), DAY)).isEqualTo(SubscriptionState.READ_ONLY);
    }

    @Test
    void aNegativeGraceSettingIsTreatedAsNone() {
        assertThat(SubscriptionPolicy.stateOf(trial(DAY), DAY.plusDays(1), -5)).isEqualTo(SubscriptionState.READ_ONLY);
    }

    // ---------- never billed, and manual overrides ----------

    @Test
    void aClientWhoIsNeverBilledIsAlwaysActive() {
        assertThat(state(new SubscriptionFacts(true, null, null, null), DAY.plusYears(30))).isEqualTo(SubscriptionState.ACTIVE);
    }

    @Test
    void aPersonsOverrideWinsOverEverythingElse() {
        assertThat(state(new SubscriptionFacts(true, "SUSPENDED", null, DAY.plusYears(1)), DAY)).isEqualTo(SubscriptionState.SUSPENDED);
        assertThat(state(new SubscriptionFacts(false, "PENDING", DAY.plusDays(9), null), DAY)).isEqualTo(SubscriptionState.PENDING);
        assertThat(state(new SubscriptionFacts(false, "CANCELLED", null, DAY.plusDays(9)), DAY)).isEqualTo(SubscriptionState.CANCELLED);
    }

    @Test
    void anythingUnrecognisedIsSwitchedOffNeverLeftOpen() {
        assertThat(state(null, DAY)).isEqualTo(SubscriptionState.SUSPENDED);
        assertThat(state(new SubscriptionFacts(false, "BANNED", null, DAY.plusDays(9)), DAY)).isEqualTo(SubscriptionState.SUSPENDED);
    }

    // ---------- what each state allows ----------

    @Test
    void everyStateMapsToTheRightAccess() {
        assertThat(SubscriptionState.TRIAL.access()).isEqualTo(AccessLevel.FULL);
        assertThat(SubscriptionState.ACTIVE.access()).isEqualTo(AccessLevel.FULL);
        assertThat(SubscriptionState.GRACE.access()).isEqualTo(AccessLevel.FULL);
        assertThat(SubscriptionState.READ_ONLY.access()).isEqualTo(AccessLevel.READ_ONLY);
        assertThat(SubscriptionState.PENDING.access()).isEqualTo(AccessLevel.NONE);
        assertThat(SubscriptionState.SUSPENDED.access()).isEqualTo(AccessLevel.NONE);
        assertThat(SubscriptionState.CANCELLED.access()).isEqualTo(AccessLevel.NONE);
    }

    @Test
    void daysLeftShowsTheCountdownThatMatters() {
        assertThat(SubscriptionPolicy.daysLeft(trial(DAY.plusDays(5)), DAY, GRACE)).isEqualTo(5);
        assertThat(SubscriptionPolicy.daysLeft(trial(DAY), DAY, GRACE)).isZero();
        assertThat(SubscriptionPolicy.daysLeft(trial(DAY.minusDays(2)), DAY, GRACE)).isEqualTo(5);   // 5 days of grace left
        assertThat(SubscriptionPolicy.daysLeft(trial(DAY.minusDays(30)), DAY, GRACE)).isNull();     // read-only: nothing left
        assertThat(SubscriptionPolicy.daysLeft(new SubscriptionFacts(true, null, null, null), DAY, GRACE)).isNull();
    }

    // ---------- the requests each level lets through ----------

    private static final String SHOP = UUID.randomUUID().toString();

    @Test
    void fullAccessPermitsEverything() {
        assertThat(SubscriptionPolicy.permits(AccessLevel.FULL, "POST", "/api/v1/shops/" + SHOP + "/sales")).isTrue();
        assertThat(SubscriptionPolicy.permits(AccessLevel.FULL, "DELETE", "/anything")).isTrue();
    }

    @Test
    void aSwitchedOffClientCanOnlySeeWhyAndSignOut() {
        assertThat(SubscriptionPolicy.permits(AccessLevel.NONE, "GET", "/api/v1/me")).isTrue();
        assertThat(SubscriptionPolicy.permits(AccessLevel.NONE, "POST", "/api/v1/auth/logout")).isTrue();
        assertThat(SubscriptionPolicy.permits(AccessLevel.NONE, "GET", "/api/v1/shops")).isFalse();
        assertThat(SubscriptionPolicy.permits(AccessLevel.NONE, "POST", "/api/v1/auth/change-password")).isFalse();
    }

    @Test
    void readOnlyLooksAtEverythingAndChangesNothingExceptTheEveningClose() {
        String shop = "/api/v1/shops/" + SHOP;
        assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "GET", shop + "/sales")).isTrue();
        assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "get", "/api/v1/businesses/x/dashboard")).isTrue();

        for (String path : new String[]{shop + "/sales", shop + "/money-movements", shop + "/debt-payments",
                shop + "/inventory/" + SHOP + "/receipts", shop + "/days"}) {
            assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "POST", path)).as(path).isFalse();
        }
        assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "PUT", shop + "/inventory/" + SHOP)).isFalse();
        assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "DELETE", shop + "/cashiers/" + SHOP)).isFalse();

        assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "POST", shop + "/days/current/cash-counts")).isTrue();
        assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "POST", shop + "/days/current/close")).isTrue();
        assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "POST", shop + "/days/current/close/")).isTrue();   // trailing slash
        assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "POST", "/api/v1/auth/logout")).isTrue();
        assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "POST", "/api/v1/auth/change-password")).isTrue();
    }

    @Test
    void pathTricksNeverSlipASaleThroughReadOnly() {
        String shop = "/api/v1/shops/" + SHOP;
        String[] tricks = {shop + "/days/current/close/../../sales", shop + "/days/current/close;x=1",
                shop + "/days/current/close%2f..%2fsales", shop + "//days/current/close", shop + "/days/current/close/extra",
                "/api/v1/shops/not-a-uuid/days/current/close", shop + "/days/current/closed"};
        for (String path : tricks) {
            assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "POST", path)).as(path).isFalse();
        }
        assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "POST", null)).isFalse();
        assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, "POST", "")).isFalse();
        assertThat(SubscriptionPolicy.permits(AccessLevel.READ_ONLY, null, shop + "/sales")).isFalse();
    }
}

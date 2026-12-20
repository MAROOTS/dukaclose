package com.dukaclose.api.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.auth.User;
import com.dukaclose.api.business.Business;
import com.dukaclose.api.business.BusinessMembership;
import com.dukaclose.api.business.Role;
import com.dukaclose.api.business.Shop;
import com.dukaclose.api.business.ShopMembership;
import com.dukaclose.api.day.BusinessClock;
import com.dukaclose.api.support.AbstractApiTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/** The platform console's client work: who may use it, onboarding, the lifecycle, payments and passwords. */
class PlatformClientsApiTest extends AbstractApiTest {

    static final String ADMIN = "+254700008001";
    static final String OWNER = "+254700008002";
    static final String CASHIER = "+254700008003";
    static final String PASSWORD = "kahawa-tamu-9";
    static final String CLIENTS = "/api/v1/platform/clients";

    @Autowired BusinessClock clock;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    LocalDate today;
    User admin, owner, cashier;
    Business client;
    Shop shop;

    @BeforeEach
    void world() {
        today = clock.today();
        admin = newUser("Platform Owner", ADMIN, PASSWORD);
        client = businesses.save(new Business("Mama Mboga"));
        shop = shops.save(new Shop(client.getId(), "Gikomba"));
        owner = newUser("Wanjiru", OWNER, PASSWORD);
        businessMemberships.save(new BusinessMembership(client.getId(), owner.getId(), Role.OWNER));
        cashier = newUser("Kamau", CASHIER, PASSWORD);
        shopMemberships.save(new ShopMembership(shop.getId(), cashier.getId(), Role.CASHIER));
        em.flush();
        jdbc.update("insert into platform_admins (user_id) values (?)", admin.getId());
        subscription(client, null, today.plusDays(10), null, false);
    }

    // ---------- helpers ----------

    private MockHttpSession asAdmin() throws Exception {
        return loginAs(ADMIN, PASSWORD);
    }

    private String clientUrl(Business b, String rest) {
        return CLIENTS + "/" + b.getId() + rest;
    }

    private ResultActions pay(MockHttpSession session, String method, String reference, int months) throws Exception {
        String ref = reference == null ? "null" : "\"" + reference + "\"";
        return doPost(session, clientUrl(client, "/payments"),
                "{\"amountMinor\":150000,\"method\":\"%s\",\"reference\":%s,\"months\":%d}".formatted(method, ref, months));
    }

    private ResultActions openDay(MockHttpSession session) throws Exception {
        return doPost(session, "/api/v1/shops/" + shop.getId() + "/days", "{\"openingFloatMinor\":0}");
    }

    private List<String> eventKinds(Business b) {
        return jdbc.queryForList("select kind from platform_events where business_id = ? order by seq", String.class, b.getId());
    }

    // ---------- who may use the console ----------

    @Test
    void onlyPlatformAdminsGetIn() throws Exception {
        String[] reads = {CLIENTS, clientUrl(client, ""), "/api/v1/platform/plans", "/api/v1/platform/settings",
                "/api/v1/platform/events"};
        for (MockHttpSession outsider : new MockHttpSession[]{loginAs(OWNER, PASSWORD), loginAs(CASHIER, PASSWORD)}) {
            for (String url : reads) {
                doGet(outsider, url).andExpect(status().isForbidden());
            }
            doPost(outsider, clientUrl(client, "/trial-extensions"), "{\"days\":30}").andExpect(status().isForbidden());
            pay(outsider, "CASH", null, 12).andExpect(status().isForbidden());
        }
        doGet(null, CLIENTS).andExpect(status().isUnauthorized());
        doGet(asAdmin(), CLIENTS).andExpect(status().isOk());
    }

    @Test
    void anAdminCanNeverReadAClientsShopRecords() throws Exception {
        MockHttpSession session = asAdmin();

        for (String url : new String[]{"/api/v1/shops/" + shop.getId() + "/sales",
                "/api/v1/shops/" + shop.getId() + "/days/current", "/api/v1/shops/" + shop.getId() + "/inventory",
                "/api/v1/businesses/" + client.getId() + "/items", "/api/v1/businesses/" + client.getId() + "/audit-events",
                "/api/v1/businesses/" + client.getId() + "/subscription"}) {
            doGet(session, url).andExpect(status().isForbidden());
        }
    }

    @Test
    void theClientPageShowsWhoTheyAreAndNoShopRecords() throws Exception {
        String body = doGet(asAdmin(), clientUrl(client, "")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Map<String, Object> detail = JsonPath.read(body, "$");
        assertThat(detail).containsOnlyKeys("summary", "notes", "approvedAt", "owners", "shops", "payments");
        List<Map<String, Object>> shops = JsonPath.read(body, "$.shops");
        assertThat(shops).singleElement().satisfies(s -> assertThat(s).containsOnlyKeys("id", "name", "active"));
        assertThat((String) JsonPath.read(body, "$.summary.ownerName")).isEqualTo("Wanjiru");
        assertThat((String) JsonPath.read(body, "$.summary.ownerPhone")).isEqualTo(OWNER);
        assertThat((String) JsonPath.read(body, "$.summary.state")).isEqualTo("TRIAL");
        assertThat((Integer) JsonPath.read(body, "$.summary.shopCount")).isEqualTo(1);
    }

    @Test
    void pendingClientsComeFirstInTheList() throws Exception {
        Business waiting = businesses.save(new Business("Zawadi Shop"));
        subscription(waiting, "PENDING", null, null, false);

        String body = doGet(asAdmin(), CLIENTS).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat((String) JsonPath.read(body, "$[0].businessId")).isEqualTo(waiting.getId().toString());
        assertThat((String) JsonPath.read(body, "$[0].state")).isEqualTo("PENDING");
    }

    @Test
    void anUnknownClientIsNotFound() throws Exception {
        doGet(asAdmin(), CLIENTS + "/" + UUID.randomUUID()).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLIENT_NOT_FOUND"));
    }

    // ---------- onboarding by hand ----------

    @Test
    void aClientCreatedByHandStartsOnTrialAndTheOwnerMustChooseTheirOwnPassword() throws Exception {
        String body = doPost(asAdmin(), CLIENTS, """
                {"businessName":"Kibanda Kizuri","ownerName":"Halima","ownerPhone":"0711 222 333",
                 "temporaryPassword":"mwanzo-mpya-7","planCode":"growth","trialDays":30,"billingExempt":false}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.summary.state").value("TRIAL"))
                .andExpect(jsonPath("$.summary.planCode").value("GROWTH"))
                .andExpect(jsonPath("$.summary.trialEndsOn").value(today.plusDays(30).toString()))
                .andExpect(jsonPath("$.summary.signupSource").value("ADMIN"))
                .andExpect(jsonPath("$.owners[0].phone").value("+254711222333"))
                .andExpect(jsonPath("$.owners[0].mustChangePassword").value(true))
                .andExpect(jsonPath("$.approvedAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        UUID created = UUID.fromString(JsonPath.read(body, "$.summary.businessId"));

        MockHttpSession halima = loginAs("+254711222333", "mwanzo-mpya-7");
        doGet(halima, "/api/v1/me").andExpect(jsonPath("$.user.mustChangePassword").value(true))
                .andExpect(jsonPath("$.businesses[0].name").value("Kibanda Kizuri"));
        doPost(halima, "/api/v1/auth/change-password",
                "{\"currentPassword\":\"mwanzo-mpya-7\",\"newPassword\":\"duka-langu-2027\"}").andExpect(status().isOk());
        doPost(halima, "/api/v1/shops", "{\"businessId\":\"%s\",\"name\":\"Eastleigh\"}".formatted(created))
                .andExpect(status().isCreated());

        assertThat(jdbc.queryForList("select kind from platform_events where business_id = ?", String.class, created))
                .containsExactly("CLIENT_CREATED");
    }

    @Test
    void withoutATrialLengthTheCurrentDefaultIsUsed() throws Exception {
        MockHttpSession session = asAdmin();
        doPut(session, "/api/v1/platform/settings/trial_days", "{\"value\":\"21\"}").andExpect(status().isOk());

        doPost(session, CLIENTS, """
                {"businessName":"Kibanda","ownerName":"Halima","ownerPhone":"0711222333",
                 "temporaryPassword":"mwanzo-mpya-7","planCode":"STARTER"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.summary.trialEndsOn").value(today.plusDays(21).toString()))
                .andExpect(jsonPath("$.summary.billingExempt").value(false));
    }

    @Test
    void aClientIsNotCreatedFromBadDetails() throws Exception {
        MockHttpSession session = asAdmin();
        String template = """
                {"businessName":"Kibanda","ownerName":"Halima","ownerPhone":"%s","temporaryPassword":"%s","planCode":"%s"}""";

        doPost(session, CLIENTS, template.formatted(OWNER, "mwanzo-mpya-7", "STARTER")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PHONE_TAKEN"));
        doPost(session, CLIENTS, template.formatted("0711222333", "password123", "STARTER"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
        doPost(session, CLIENTS, template.formatted("0711222333", "mwanzo-mpya-7", "GOLD"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("UNKNOWN_PLAN"));
        doPost(session, CLIENTS, template.formatted("12345", "mwanzo-mpya-7", "STARTER"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PHONE"));

        assertThat(jdbc.queryForObject("select count(*) from businesses where name = 'Kibanda'", Integer.class)).isZero();
    }

    // ---------- approval, plans and trials ----------

    @Test
    void approvingAWaitingClientStartsTheirTrialToday() throws Exception {
        subscription(client, "PENDING", null, null, false);
        MockHttpSession ownerSession = loginAs(OWNER, PASSWORD);
        openDay(ownerSession).andExpect(status().isForbidden());

        doPost(asAdmin(), clientUrl(client, "/approve"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.state").value("TRIAL"))
                .andExpect(jsonPath("$.summary.trialEndsOn").value(today.plusDays(14).toString()));

        openDay(ownerSession).andExpect(status().isCreated());
        doPost(asAdmin(), clientUrl(client, "/approve"), null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_PENDING"));
        assertThat(eventKinds(client)).containsExactly("CLIENT_APPROVED");
    }

    @Test
    void changingPlanIsRecordedAndADowngradeBelowTheirShopsIsRefused() throws Exception {
        MockHttpSession session = asAdmin();
        doPut(session, clientUrl(client, "/plan"), "{\"planCode\":\"GROWTH\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.planCode").value("GROWTH"));
        shops.save(new Shop(client.getId(), "Toi Market"));
        em.flush();                                   // the shop count is read from the database

        doPut(session, clientUrl(client, "/plan"), "{\"planCode\":\"STARTER\"}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PLAN_TOO_SMALL"))
                .andExpect(jsonPath("$.message").value("This client has 2 shops and the Starter plan allows 1."));
        doPut(session, clientUrl(client, "/plan"), "{\"planCode\":\"GROWTH\"}").andExpect(status().isOk());   // no change

        assertThat(eventKinds(client)).containsExactly("PLAN_CHANGED");
    }

    @Test
    void extendingARunningTrialAddsToItsEnd() throws Exception {
        doPost(asAdmin(), clientUrl(client, "/trial-extensions"), "{\"days\":7}").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.trialEndsOn").value(today.plusDays(17).toString()));
    }

    @Test
    void extendingAnEndedTrialCountsFromTodayAndOpensTheShopAgain() throws Exception {
        subscription(client, null, today.minusDays(30), null, false);
        MockHttpSession ownerSession = loginAs(OWNER, PASSWORD);
        openDay(ownerSession).andExpect(status().isForbidden());

        doPost(asAdmin(), clientUrl(client, "/trial-extensions"), "{\"days\":7}").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.trialEndsOn").value(today.plusDays(7).toString()))
                .andExpect(jsonPath("$.summary.state").value("TRIAL"));
        openDay(ownerSession).andExpect(status().isCreated());
    }

    @Test
    void aTrialExtensionMustBeSensible() throws Exception {
        doPost(asAdmin(), clientUrl(client, "/trial-extensions"), "{\"days\":0}").andExpect(status().isBadRequest());
        doPost(asAdmin(), clientUrl(client, "/trial-extensions"), "{\"days\":365}").andExpect(status().isBadRequest());
    }

    // ---------- payments ----------

    @Test
    void paymentDuringTheTrialStartsTheDayAfterTheTrialEnds() throws Exception {
        LocalDate from = today.plusDays(11);
        pay(asAdmin(), "MPESA", "sjk1ab2cde", 1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.payments[0].periodFrom").value(from.toString()))
                .andExpect(jsonPath("$.payments[0].periodTo").value(from.plusMonths(1).minusDays(1).toString()))
                .andExpect(jsonPath("$.payments[0].reference").value("SJK1AB2CDE"))
                .andExpect(jsonPath("$.payments[0].recordedBy").value("Platform Owner"))
                .andExpect(jsonPath("$.summary.paidUntil").value(from.plusMonths(1).minusDays(1).toString()))
                .andExpect(jsonPath("$.summary.state").value("ACTIVE"));
    }

    @Test
    void paymentDuringGracePaysForTheGraceDaysUsed() throws Exception {
        subscription(client, null, today.minusDays(3), null, false);

        pay(asAdmin(), "CASH", null, 1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.payments[0].periodFrom").value(today.minusDays(2).toString()));
    }

    @Test
    void paymentAfterGoingReadOnlyStartsTodayAndOpensTheShopAgain() throws Exception {
        subscription(client, null, today.minusDays(30), null, false);
        MockHttpSession ownerSession = loginAs(OWNER, PASSWORD);
        openDay(ownerSession).andExpect(status().isForbidden());

        pay(asAdmin(), "CASH", null, 3).andExpect(status().isCreated())
                .andExpect(jsonPath("$.payments[0].periodFrom").value(today.toString()))
                .andExpect(jsonPath("$.payments[0].periodTo").value(today.plusMonths(3).minusDays(1).toString()));

        openDay(ownerSession).andExpect(status().isCreated());
    }

    @Test
    void aSecondPaymentFollowsOnFromTheFirst() throws Exception {
        MockHttpSession session = asAdmin();
        pay(session, "CASH", null, 1).andExpect(status().isCreated());
        LocalDate firstEnd = today.plusDays(11).plusMonths(1).minusDays(1);

        pay(session, "BANK", "TRF-77", 2).andExpect(status().isCreated())
                .andExpect(jsonPath("$.payments.length()").value(2))
                .andExpect(jsonPath("$.payments[0].periodFrom").value(firstEnd.plusDays(1).toString()))
                .andExpect(jsonPath("$.summary.paidUntil").value(firstEnd.plusDays(1).plusMonths(2).minusDays(1).toString()));
        assertThat(eventKinds(client)).containsExactly("PAYMENT_RECORDED", "PAYMENT_RECORDED");
    }

    @Test
    void anMpesaPaymentNeedsItsCodeAndACodeCountsOnce() throws Exception {
        MockHttpSession session = asAdmin();

        pay(session, "MPESA", null, 1).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MPESA_CODE_REQUIRED"));
        pay(session, "MPESA", "ABC", 1).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MPESA_CODE_REQUIRED"));
        pay(session, "MPESA", "SJK1AB2CDE", 1).andExpect(status().isCreated());
        pay(session, "MPESA", "  sjk1ab2cde ", 1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MPESA_CODE_USED"));
        pay(session, "CARD", null, 1).andExpect(status().isBadRequest());
        pay(session, "CASH", null, 0).andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("select count(*) from subscription_payments where business_id = ?",
                Integer.class, client.getId())).isEqualTo(1);
    }

    // ---------- switching off and on ----------

    @Test
    void suspendingTakesEffectAtOnceAndReactivatingRestores() throws Exception {
        MockHttpSession ownerSession = loginAs(OWNER, PASSWORD);
        MockHttpSession session = asAdmin();

        doPost(session, clientUrl(client, "/suspend"), "{\"reason\":\"Asked us to pause\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.state").value("SUSPENDED"));
        doPost(session, clientUrl(client, "/suspend"), "{\"reason\":\"Again\"}").andExpect(status().isOk());
        doGet(ownerSession, "/api/v1/shops/" + shop.getId() + "/days/current").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SUBSCRIPTION_INACTIVE"));

        doPost(session, clientUrl(client, "/reactivate"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.state").value("TRIAL"));
        doGet(ownerSession, "/api/v1/shops/" + shop.getId() + "/days/current").andExpect(status().isOk());

        doPost(session, clientUrl(client, "/reactivate"), null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_SWITCHED_OFF"));
        assertThat(eventKinds(client)).containsExactly("CLIENT_SUSPENDED", "CLIENT_REACTIVATED");
    }

    @Test
    void aReactivatedClientWhoseTimeRanOutComesBackReadOnly() throws Exception {
        subscription(client, null, today.minusDays(30), null, false);
        MockHttpSession session = asAdmin();

        doPost(session, clientUrl(client, "/cancel"), "{\"reason\":\"Closed the shop\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.state").value("CANCELLED"));
        doPost(session, clientUrl(client, "/reactivate"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.state").value("READ_ONLY"));
    }

    @Test
    void switchingOffNeedsAReason() throws Exception {
        doPost(asAdmin(), clientUrl(client, "/suspend"), "{\"reason\":\" \"}").andExpect(status().isBadRequest());
    }

    // ---------- the owner's password, and notes ----------

    @Test
    void resettingTheOwnersPasswordEndsTheirSessionsAndForcesANewOne() throws Exception {
        MockHttpSession ownerSession = loginAs(OWNER, PASSWORD);

        doPost(asAdmin(), clientUrl(client, "/owners/" + owner.getId() + "/reset-password"),
                "{\"newPassword\":\"muda-mfupi-42\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.owners[0].mustChangePassword").value(true));

        doGet(ownerSession, "/api/v1/me").andExpect(status().isUnauthorized());
        doGet(loginAs(OWNER, "muda-mfupi-42"), "/api/v1/shops").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        assertThat(eventKinds(client)).containsExactly("OWNER_PASSWORD_RESET");
    }

    @Test
    void onlyAnOwnerOfThatClientCanBeResetAndNeverAnAdmin() throws Exception {
        MockHttpSession session = asAdmin();
        String reset = "{\"newPassword\":\"muda-mfupi-42\"}";

        doPost(session, clientUrl(client, "/owners/" + cashier.getId() + "/reset-password"), reset)
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("OWNER_NOT_FOUND"));
        doPost(session, clientUrl(client, "/owners/" + owner.getId() + "/reset-password"), "{\"newPassword\":\"password123\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));

        businessMemberships.save(new BusinessMembership(client.getId(), admin.getId(), Role.OWNER));
        em.flush();
        doPost(session, clientUrl(client, "/owners/" + admin.getId() + "/reset-password"), reset)
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ADMIN_PASSWORD"));
    }

    @Test
    void notesAreKeptAndClearedWithTheHistory() throws Exception {
        MockHttpSession session = asAdmin();

        doPut(session, clientUrl(client, "/notes"), "{\"notes\":\"  Pays on the 5th. Ask for Wanjiru. \"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.notes").value("Pays on the 5th. Ask for Wanjiru."));
        doPut(session, clientUrl(client, "/notes"), "{\"notes\":\"\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.notes").doesNotExist());

        assertThat(eventKinds(client)).containsExactly("NOTE_CHANGED", "NOTE_CHANGED");
    }

    @Test
    void everyActionNamesWhoDidIt() throws Exception {
        doPost(asAdmin(), clientUrl(client, "/trial-extensions"), "{\"days\":5}").andExpect(status().isOk());

        doGet(asAdmin(), "/api/v1/platform/events?businessId=" + client.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].kind").value("TRIAL_EXTENDED"))
                .andExpect(jsonPath("$[0].actorName").value("Platform Owner"))
                .andExpect(jsonPath("$[0].businessName").value("Mama Mboga"))
                .andExpect(jsonPath("$[0].details.days").value(5))
                .andExpect(jsonPath("$[0].details.to").value(containsString(today.plusDays(15).toString())));
    }
}

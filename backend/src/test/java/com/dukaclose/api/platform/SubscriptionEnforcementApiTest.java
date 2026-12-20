package com.dukaclose.api.platform;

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
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/** What each subscription state lets a client do, through the real API. */
class SubscriptionEnforcementApiTest extends AbstractApiTest {

    static final String OWNER = "+254700007001";
    static final String CASHIER = "+254700007002";
    static final String NEIGHBOUR = "+254700007009";
    static final String PASSWORD = "kahawa-tamu-9";

    @Autowired BusinessClock clock;
    @Autowired JdbcTemplate jdbc;

    LocalDate today;
    Business business, neighbour;
    Shop shop, neighbourShop;
    User owner, cashier, neighbourOwner;

    @BeforeEach
    void world() {
        today = clock.today();
        business = businesses.save(new Business("Duka Yetu"));
        shop = shops.save(new Shop(business.getId(), "Kikuyu"));
        owner = newUser("Akinyi", OWNER, PASSWORD);
        businessMemberships.save(new BusinessMembership(business.getId(), owner.getId(), Role.OWNER));
        cashier = newUser("Otieno", CASHIER, PASSWORD);
        shopMemberships.save(new ShopMembership(shop.getId(), cashier.getId(), Role.CASHIER));

        neighbour = businesses.save(new Business("Jirani Stores"));
        neighbourShop = shops.save(new Shop(neighbour.getId(), "Jirani Main"));
        neighbourOwner = newUser("Jirani", NEIGHBOUR, PASSWORD);
        businessMemberships.save(new BusinessMembership(neighbour.getId(), neighbourOwner.getId(), Role.OWNER));

        subscription(business, null, today.plusDays(10), null, false);         // a trial with ten days left
        subscription(neighbour, null, today.plusDays(10), null, false);
    }

    // ---------- helpers ----------

    private void readOnly(Business b) {
        subscription(b, null, today.minusDays(30), null, false);
    }

    private String shopUrl(Shop s) {
        return "/api/v1/shops/" + s.getId();
    }

    private ResultActions openDay(MockHttpSession session, Shop s) throws Exception {
        return doPost(session, shopUrl(s) + "/days", "{\"openingFloatMinor\":0}");
    }

    private String countDrawer(MockHttpSession session, Shop s) throws Exception {
        String body = doPostWithKey(session, shopUrl(s) + "/days/current/cash-counts", UUID.randomUUID().toString(),
                "{\"countedMinor\":0}").andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private ResultActions close(MockHttpSession session, Shop s, String countId) throws Exception {
        return doPostWithKey(session, shopUrl(s) + "/days/current/close", UUID.randomUUID().toString(),
                "{\"cashCountId\":\"%s\"}".formatted(countId));
    }

    private static void refusedReadOnly(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SUBSCRIPTION_READ_ONLY"));
    }

    private static void refusedInactive(ResultActions result, String messageFragment) throws Exception {
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SUBSCRIPTION_INACTIVE"))
                .andExpect(jsonPath("$.message").value(containsString(messageFragment)));
    }

    // ---------- full access ----------

    @Test
    void aClientOnTrialCanDoEverything() throws Exception {
        openDay(loginAs(OWNER, PASSWORD), shop).andExpect(status().isCreated());
    }

    @Test
    void graceStillAllowsEverything() throws Exception {
        subscription(business, null, today.minusDays(3), null, false);
        openDay(loginAs(OWNER, PASSWORD), shop).andExpect(status().isCreated());
    }

    @Test
    void aClientWhoIsNeverBilledIsNeverLimited() throws Exception {
        subscription(business, null, null, null, true);
        openDay(loginAs(OWNER, PASSWORD), shop).andExpect(status().isCreated());
    }

    // ---------- read-only ----------

    @Test
    void aReadOnlyClientCanLookButNotRecord() throws Exception {
        readOnly(business);
        MockHttpSession session = loginAs(OWNER, PASSWORD);

        doGet(session, shopUrl(shop) + "/days/current").andExpect(status().isOk());
        doGet(session, shopUrl(shop) + "/sales").andExpect(status().isOk());
        doGet(session, "/api/v1/businesses/" + business.getId() + "/items").andExpect(status().isOk());

        refusedReadOnly(openDay(session, shop));
        refusedReadOnly(doPost(session, "/api/v1/businesses/" + business.getId() + "/items",
                "{\"name\":\"Soda\",\"unit\":\"PIECE\"}"));
        refusedReadOnly(doPost(session, "/api/v1/businesses/" + business.getId() + "/cashiers",
                "{\"displayName\":\"New\",\"phone\":\"0711000999\",\"password\":\"kahawa-tamu-9\",\"shopIds\":[\"%s\"]}"
                        .formatted(shop.getId())));
    }

    @Test
    void aReadOnlyClientCanStillFinishTheEveningClose() throws Exception {
        MockHttpSession session = loginAs(OWNER, PASSWORD);
        openDay(session, shop).andExpect(status().isCreated());
        readOnly(business);                                                  // lapses while the day is open

        String countId = countDrawer(session, shop);
        close(session, shop, countId).andExpect(status().isCreated());

        refusedReadOnly(openDay(session, shop));                             // but cannot start another day
    }

    @Test
    void cashiersAreLimitedTheSameWay() throws Exception {
        readOnly(business);
        MockHttpSession session = loginAs(CASHIER, PASSWORD);

        doGet(session, shopUrl(shop) + "/days/current").andExpect(status().isOk());
        refusedReadOnly(openDay(session, shop));
    }

    @Test
    void creatingAShopNeedsFullAccessToo() throws Exception {
        onPlan(business, "BUSINESS");
        readOnly(business);

        refusedReadOnly(doPost(loginAs(OWNER, PASSWORD), "/api/v1/shops",
                "{\"businessId\":\"%s\",\"name\":\"Ruiru\"}".formatted(business.getId())));
    }

    // ---------- switched off ----------

    @Test
    void aSuspendedClientCanOnlySeeWhy() throws Exception {
        subscription(business, "SUSPENDED", today.plusDays(10), null, false);
        MockHttpSession session = loginAs(OWNER, PASSWORD);

        refusedInactive(doGet(session, shopUrl(shop) + "/days/current"), "switched off");
        refusedInactive(doGet(session, "/api/v1/businesses/" + business.getId() + "/items"), "switched off");
        doGet(session, "/api/v1/me").andExpect(status().isOk());
        doGet(session, "/api/v1/businesses/" + business.getId() + "/subscription").andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SUSPENDED"));
        doPost(session, "/api/v1/auth/logout", null).andExpect(status().isNoContent());
    }

    @Test
    void aPendingClientIsToldTheyAreWaiting() throws Exception {
        subscription(business, "PENDING", null, null, false);
        refusedInactive(doGet(loginAs(OWNER, PASSWORD), shopUrl(shop) + "/days/current"), "waiting for approval");
    }

    @Test
    void aCancelledClientIsToldTheAccountIsClosed() throws Exception {
        subscription(business, "CANCELLED", null, today.plusDays(10), false);
        refusedInactive(doGet(loginAs(OWNER, PASSWORD), shopUrl(shop) + "/days/current"), "closed");
    }

    @Test
    void aChangeOfStateTakesEffectOnTheVeryNextRequest() throws Exception {
        MockHttpSession session = loginAs(OWNER, PASSWORD);
        doGet(session, shopUrl(shop) + "/days/current").andExpect(status().isOk());

        subscription(business, "SUSPENDED", today.plusDays(10), null, false);

        refusedInactive(doGet(session, shopUrl(shop) + "/days/current"), "switched off");
    }

    // ---------- one client never affects another ----------

    @Test
    void oneClientsLapseNeverTouchesAnother() throws Exception {
        readOnly(business);
        openDay(loginAs(NEIGHBOUR, PASSWORD), neighbourShop).andExpect(status().isCreated());
    }

    @Test
    void someoneInTwoBusinessesIsLimitedOnlyInTheOneThatLapsed() throws Exception {
        shopMemberships.save(new ShopMembership(neighbourShop.getId(), owner.getId(), Role.CASHIER));
        subscription(business, "SUSPENDED", null, null, false);
        MockHttpSession session = loginAs(OWNER, PASSWORD);

        refusedInactive(openDay(session, shop), "switched off");
        openDay(session, neighbourShop).andExpect(status().isCreated());
    }

    @Test
    void someoneElsesOrAnUnknownShopIsStillJustForbidden() throws Exception {
        readOnly(neighbour);
        MockHttpSession session = loginAs(OWNER, PASSWORD);

        doGet(session, "/api/v1/shops/" + UUID.randomUUID() + "/days/current").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        doGet(session, shopUrl(neighbourShop) + "/days/current").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    // ---------- the plan's shop limit ----------

    @Test
    void thePlanLimitsHowManyShopsCanBeAdded() throws Exception {
        MockHttpSession session = loginAs(OWNER, PASSWORD);
        String body = "{\"businessId\":\"" + business.getId() + "\",\"name\":\"%s\"}";

        doPost(session, "/api/v1/shops", body.formatted("Ruiru")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PLAN_LIMIT"))
                .andExpect(jsonPath("$.message").value(containsString("Starter plan allows 1 shop")));

        onPlan(business, "GROWTH");
        doPost(session, "/api/v1/shops", body.formatted("Ruiru")).andExpect(status().isCreated());
        doPost(session, "/api/v1/shops", body.formatted("Thika")).andExpect(status().isCreated());
        doPost(session, "/api/v1/shops", body.formatted("Limuru")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("allows 3 shops")));
    }

    @Test
    void aClosedShopDoesNotCountAgainstThePlan() throws Exception {
        shop.deactivate();
        shops.save(shop);

        doPost(loginAs(OWNER, PASSWORD), "/api/v1/shops",
                "{\"businessId\":\"%s\",\"name\":\"Ruiru\"}".formatted(business.getId())).andExpect(status().isCreated());
    }

    // ---------- the banner ----------

    @Test
    void theOwnerAndTheCashiersSeeTheBanner() throws Exception {
        String url = "/api/v1/businesses/" + business.getId() + "/subscription";

        doGet(loginAs(OWNER, PASSWORD), url).andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("TRIAL"))
                .andExpect(jsonPath("$.daysLeft").value(10))
                .andExpect(jsonPath("$.coveredUntil").value(today.plusDays(10).toString()))
                .andExpect(jsonPath("$.planCode").value("STARTER"))
                .andExpect(jsonPath("$.maxShops").value(1))
                .andExpect(jsonPath("$.shopCount").value(1))
                .andExpect(jsonPath("$.billingExempt").value(false));
        doGet(loginAs(CASHIER, PASSWORD), url).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("TRIAL"));
    }

    @Test
    void theBannerCountsDownGrace() throws Exception {
        subscription(business, null, today.minusDays(2), null, false);

        doGet(loginAs(OWNER, PASSWORD), "/api/v1/businesses/" + business.getId() + "/subscription")
                .andExpect(jsonPath("$.state").value("GRACE"))
                .andExpect(jsonPath("$.daysLeft").value(5));
    }

    @Test
    void nobodyElseSeesTheBanner() throws Exception {
        String url = "/api/v1/businesses/" + business.getId() + "/subscription";

        doGet(loginAs(NEIGHBOUR, PASSWORD), url).andExpect(status().isForbidden());
        doGet(null, url).andExpect(status().isUnauthorized());
    }

    // ---------- who runs the platform ----------

    @Test
    void meSaysWhetherYouRunThePlatform() throws Exception {
        doGet(loginAs(OWNER, PASSWORD), "/api/v1/me").andExpect(jsonPath("$.user.platformAdmin").value(false));

        jdbc.update("insert into platform_admins (user_id) values (?)", owner.getId());

        doGet(loginAs(OWNER, PASSWORD), "/api/v1/me").andExpect(jsonPath("$.user.platformAdmin").value(true));
    }
}

package com.dukaclose.api.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.auth.User;
import com.dukaclose.api.business.Business;
import com.dukaclose.api.business.BusinessMembership;
import com.dukaclose.api.business.Role;
import com.dukaclose.api.business.Shop;
import com.dukaclose.api.day.BusinessClock;
import com.dukaclose.api.support.AbstractApiTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;

/** Plans, the platform's default settings, and the platform's own history. */
class PlatformPlansAndSettingsApiTest extends AbstractApiTest {

    static final String ADMIN = "+254700008101";
    static final String OWNER = "+254700008102";
    static final String PASSWORD = "kahawa-tamu-9";
    static final String PLANS = "/api/v1/platform/plans";
    static final String SETTINGS = "/api/v1/platform/settings";

    @Autowired BusinessClock clock;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    LocalDate today;
    User admin;
    Business client;

    @BeforeEach
    void world() {
        today = clock.today();
        admin = newUser("Platform Owner", ADMIN, PASSWORD);
        client = businesses.save(new Business("Mama Mboga"));
        shops.save(new Shop(client.getId(), "Gikomba"));
        shops.save(new Shop(client.getId(), "Toi Market"));
        User owner = newUser("Wanjiru", OWNER, PASSWORD);
        businessMemberships.save(new BusinessMembership(client.getId(), owner.getId(), Role.OWNER));
        em.flush();
        jdbc.update("insert into platform_admins (user_id) values (?)", admin.getId());
        onPlan(client, "GROWTH");
        subscription(client, null, today.plusDays(10), null, false);
    }

    private MockHttpSession asAdmin() throws Exception {
        return loginAs(ADMIN, PASSWORD);
    }

    private static String plan(String name, Integer maxShops, Long price, boolean active) {
        return "{\"name\":\"%s\",\"maxShops\":%s,\"monthlyPriceMinor\":%s,\"active\":%s}".formatted(name, maxShops, price, active);
    }

    private List<String> platformEvents(String kind) {
        return jdbc.queryForList("select details::text from platform_events where kind = ? order by seq", String.class, kind);
    }

    // ---------- plans ----------

    @Test
    void thePlansAreListedInOrderWithHowManyClientsUseThem() throws Exception {
        doGet(asAdmin(), PLANS).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("STARTER"))
                .andExpect(jsonPath("$[1].code").value("GROWTH"))
                .andExpect(jsonPath("$[1].maxShops").value(3))
                .andExpect(jsonPath("$[2].code").value("BUSINESS"))
                .andExpect(jsonPath("$[2].maxShops").doesNotExist());
        Integer onGrowth = jdbc.queryForObject("select count(*) from business_subscriptions s join plans p "
                + "on p.id = s.plan_id where p.code = 'GROWTH'", Integer.class);
        doGet(asAdmin(), PLANS).andExpect(jsonPath("$[1].clients").value(onGrowth));
    }

    @Test
    void aPlanCanBeRenamedAndPriced() throws Exception {
        doPut(asAdmin(), PLANS + "/GROWTH", plan("Growth", 3, 250000L, true)).andExpect(status().isOk())
                .andExpect(jsonPath("$[1].monthlyPriceMinor").value(250000));

        assertThat(platformEvents("PLAN_EDITED")).singleElement().asString()
                .contains("\"plan\": \"GROWTH\"").contains("\"monthlyPriceMinor\": 250000");
    }

    @Test
    void aPlanLimitCannotDropBelowWhatAClientAlreadyHas() throws Exception {
        MockHttpSession session = asAdmin();

        doPut(session, PLANS + "/GROWTH", plan("Growth", 1, null, true)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PLAN_IN_USE"))
                .andExpect(jsonPath("$.message").value("1 client on this plan already has more shops than that."));
        doPut(session, PLANS + "/GROWTH", plan("Growth", 2, null, true)).andExpect(status().isOk());
    }

    @Test
    void aRetiredPlanStaysWithItsClientsButCannotBeChosen() throws Exception {
        MockHttpSession session = asAdmin();
        doPut(session, PLANS + "/GROWTH", plan("Growth", 3, null, false)).andExpect(status().isOk())
                .andExpect(jsonPath("$[1].active").value(false));

        doGet(session, "/api/v1/platform/clients/" + client.getId()).andExpect(jsonPath("$.summary.planCode").value("GROWTH"));
        doPut(session, "/api/v1/platform/clients/" + client.getId() + "/plan", "{\"planCode\":\"BUSINESS\"}")
                .andExpect(status().isOk());
        doPut(session, "/api/v1/platform/clients/" + client.getId() + "/plan", "{\"planCode\":\"GROWTH\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("UNKNOWN_PLAN"));
    }

    @Test
    void badPlanEditsAreRefused() throws Exception {
        MockHttpSession session = asAdmin();
        doPut(session, PLANS + "/GOLD", plan("Gold", 5, null, true)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLAN_NOT_FOUND"));
        doPut(session, PLANS + "/GROWTH", plan("Growth", 0, null, true)).andExpect(status().isBadRequest());
        doPut(session, PLANS + "/GROWTH", plan("Growth", 3, -1L, true)).andExpect(status().isBadRequest());
    }

    // ---------- settings ----------

    @Test
    void theDefaultsAreListed() throws Exception {
        doGet(asAdmin(), SETTINGS).andExpect(status().isOk())
                .andExpect(jsonPath("$.trial_days").value("14"))
                .andExpect(jsonPath("$.grace_days").value("7"))
                .andExpect(jsonPath("$.require_approval").value("true"));
    }

    @Test
    void aShorterGraceTakesEffectStraightAway() throws Exception {
        subscription(client, null, today.minusDays(5), null, false);                  // five days late: in grace
        MockHttpSession ownerSession = loginAs(OWNER, PASSWORD);
        String openDay = "/api/v1/shops/" + shops.findByBusinessId(client.getId()).get(0).getId() + "/days";

        doPut(asAdmin(), SETTINGS + "/grace_days", "{\"value\":\"3\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.grace_days").value("3"));

        doPost(ownerSession, openDay, "{\"openingFloatMinor\":0}").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SUBSCRIPTION_READ_ONLY"));
    }

    @Test
    void settingsMustBeSensible() throws Exception {
        MockHttpSession session = asAdmin();
        doPut(session, SETTINGS + "/grace_days", "{\"value\":\"40\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SETTING"));
        doPut(session, SETTINGS + "/trial_days", "{\"value\":\"two weeks\"}").andExpect(status().isBadRequest());
        doPut(session, SETTINGS + "/trial_days", "{\"value\":\"-1\"}").andExpect(status().isBadRequest());
        doPut(session, SETTINGS + "/require_approval", "{\"value\":\"maybe\"}").andExpect(status().isBadRequest());
        doPut(session, SETTINGS + "/currency", "{\"value\":\"KES\"}").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SETTING_NOT_FOUND"));

        doGet(session, SETTINGS).andExpect(jsonPath("$.grace_days").value("7"));
    }

    @Test
    void onlyARealChangeIsRecorded() throws Exception {
        MockHttpSession session = asAdmin();
        doPut(session, SETTINGS + "/require_approval", "{\"value\":\"false\"}").andExpect(status().isOk());
        doPut(session, SETTINGS + "/require_approval", "{\"value\":\" false \"}").andExpect(status().isOk());

        assertThat(platformEvents("SETTING_CHANGED")).singleElement().asString()
                .contains("\"from\": \"true\"").contains("\"to\": \"false\"");
    }

    // ---------- the platform's history ----------

    @Test
    void theHistoryIsNewestFirstAndCanBeNarrowed() throws Exception {
        MockHttpSession session = asAdmin();
        doPut(session, SETTINGS + "/trial_days", "{\"value\":\"21\"}").andExpect(status().isOk());
        doPost(session, "/api/v1/platform/clients/" + client.getId() + "/trial-extensions", "{\"days\":3}")
                .andExpect(status().isOk());

        doGet(session, "/api/v1/platform/events?limit=2").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].kind").value("TRIAL_EXTENDED"))
                .andExpect(jsonPath("$[1].kind").value("SETTING_CHANGED"))
                .andExpect(jsonPath("$[1].businessId").doesNotExist());
        doGet(session, "/api/v1/platform/events?businessId=" + client.getId())
                .andExpect(jsonPath("$.length()").value(1));
    }
}

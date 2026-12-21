package com.dukaclose.api.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.auth.User;
import com.dukaclose.api.business.Business;
import com.dukaclose.api.business.BusinessMembership;
import com.dukaclose.api.business.Role;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** Self-signup from close.digiduka.co.ke/signup: the account, the wait, your approval or refusal, and the limits. */
class SignupApiTest extends AbstractApiTest {

    static final String ADMIN = "+254700009001";
    static final String ADMIN_PASSWORD = "kahawa-tamu-9";
    static final String PHONE = "+254711009002";
    static final String PASSWORD = "chai-ya-asubuhi-7";
    static final String SIGNUP = "/api/v1/signup";
    static final String CLIENTS = "/api/v1/platform/clients";

    @Autowired BusinessClock clock;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    LocalDate today;

    @BeforeEach
    void world() {
        today = clock.today();
        User admin = newUser("Platform Owner", ADMIN, ADMIN_PASSWORD);
        em.flush();
        jdbc.update("insert into platform_admins (user_id) values (?)", admin.getId());
    }

    // ---------- helpers ----------

    private String form(String businessName, String ownerName, String phone, String password, String plan, boolean terms) {
        return """
                {"businessName":"%s","ownerName":"%s","phone":"%s","password":"%s","planCode":"%s","acceptTerms":%s}"""
                .formatted(businessName, ownerName, phone, password, plan, terms);
    }

    private String form() {
        return form("Mama Njeri Duka", "Njeri Wambui", "0711 009 002", PASSWORD, "GROWTH", true);
    }

    /** Signs up from one address, as a browser with no session would. */
    private ResultActions signup(String json, String ip) throws Exception {
        return mvc.perform(post(SIGNUP).with(csrf()).with(r -> { r.setRemoteAddr(ip); return r; })
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions signup(String json) throws Exception {
        return signup(json, "196.201.214.10");
    }

    private MockHttpSession signedUp(String json) throws Exception {
        MvcResult result = signup(json).andExpect(status().isCreated()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private UUID businessOf(String phone) {
        return jdbc.queryForObject("""
                select m.business_id from business_memberships m join users u on u.id = m.user_id
                 where u.login_identifier = ? and m.role = 'OWNER'""", UUID.class, phone);
    }

    private Map<String, Object> subscriptionRow(UUID businessId) {
        return jdbc.queryForMap("""
                select s.state_override, s.signup_source, s.trial_ends_on, s.approved_at, p.code as plan
                  from business_subscriptions s join plans p on p.id = s.plan_id where s.business_id = ?""", businessId);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private ResultActions addShop(MockHttpSession session, UUID businessId) throws Exception {
        return doPost(session, "/api/v1/shops", "{\"businessId\":\"%s\",\"name\":\"Duka la Kwanza\"}".formatted(businessId));
    }

    // ---------- what the page shows first ----------

    @Test
    void anyoneCanSeeThePlansWithoutPrices() throws Exception {
        jdbc.update("update plans set monthly_price_minor = 150000 where code = 'STARTER'");
        jdbc.update("update plans set active = false where code = 'BUSINESS'");

        String body = doGet(null, SIGNUP + "/options").andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalRequired").value(true))
                .andExpect(jsonPath("$.trialDays").value(14))
                .andExpect(jsonPath("$.termsVersion").value(SignupService.TERMS_VERSION))
                .andReturn().getResponse().getContentAsString();

        List<Map<String, Object>> plans = JsonPath.read(body, "$.plans");
        assertThat(plans).extracting(p -> p.get("code")).containsExactly("STARTER", "GROWTH");
        assertThat(plans).allSatisfy(p -> assertThat(p).containsOnlyKeys("code", "name", "maxShops"));
    }

    // ---------- signing up and waiting ----------

    @Test
    void aSignupWaitsForApprovalAndIsSignedInAtOnce() throws Exception {
        MvcResult result = signup(form()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.displayName").value("Njeri Wambui"))
                .andExpect(jsonPath("$.user.loginIdentifier").value(PHONE))
                .andExpect(jsonPath("$.user.mustChangePassword").value(false))
                .andExpect(jsonPath("$.businesses[0].name").value("Mama Njeri Duka"))
                .andExpect(jsonPath("$.shops").isEmpty())
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        UUID businessId = businessOf(PHONE);

        Map<String, Object> row = subscriptionRow(businessId);
        assertThat(row.get("state_override")).isEqualTo("PENDING");
        assertThat(row.get("signup_source")).isEqualTo("SELF");
        assertThat(row.get("plan")).isEqualTo("GROWTH");
        assertThat(row.get("trial_ends_on")).isNull();
        assertThat(row.get("approved_at")).isNull();

        // the session works, and shows them where they stand, but nothing else
        doGet(session, "/api/v1/me").andExpect(status().isOk());
        doGet(session, "/api/v1/businesses/" + businessId + "/subscription").andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("PENDING"));
        addShop(session, businessId).andExpect(status().isForbidden());
        doGet(session, "/api/v1/businesses/" + businessId + "/items").andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select count(*) from shops where business_id = ?", Integer.class, businessId))
                .isZero();

        // and later they sign in with the password they chose
        loginAs(PHONE, PASSWORD);
    }

    @Test
    void theSignupIsInThePlatformHistoryWithTheTermsTheyAccepted() throws Exception {
        signedUp(form());
        UUID businessId = businessOf(PHONE);

        Map<String, Object> event = jdbc.queryForMap("""
                select e.kind, e.details::text as details, u.login_identifier as actor
                  from platform_events e join users u on u.id = e.actor_id where e.business_id = ?""", businessId);
        assertThat(event.get("kind")).isEqualTo("CLIENT_SIGNED_UP");
        assertThat(event.get("actor")).isEqualTo(PHONE);
        assertThat((String) event.get("details")).contains("\"termsVersion\": \"" + SignupService.TERMS_VERSION + "\"")
                .contains("\"plan\": \"GROWTH\"").contains("\"waitsForApproval\": true");
    }

    @Test
    void approvalStartsTheTrialAndOpensTheApp() throws Exception {
        MockHttpSession owner = signedUp(form());
        UUID businessId = businessOf(PHONE);

        doPost(loginAs(ADMIN, ADMIN_PASSWORD), CLIENTS + "/" + businessId + "/approve", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.state").value("TRIAL"))
                .andExpect(jsonPath("$.summary.signupSource").value("SELF"))
                .andExpect(jsonPath("$.summary.trialEndsOn").value(today.plusDays(14).toString()));

        addShop(owner, businessId).andExpect(status().isCreated());
    }

    @Test
    void withApprovalSwitchedOffTheTrialStartsAtOnce() throws Exception {
        jdbc.update("update platform_settings set value = 'false' where key = 'require_approval'");
        jdbc.update("update platform_settings set value = '21' where key = 'trial_days'");

        doGet(null, SIGNUP + "/options").andExpect(jsonPath("$.approvalRequired").value(false));
        MockHttpSession owner = signedUp(form());
        UUID businessId = businessOf(PHONE);

        Map<String, Object> row = subscriptionRow(businessId);
        assertThat(row.get("state_override")).isNull();
        assertThat(row.get("approved_at")).isNotNull();
        assertThat(row.get("trial_ends_on").toString()).isEqualTo(today.plusDays(21).toString());
        addShop(owner, businessId).andExpect(status().isCreated());
    }

    // ---------- what is refused, and that a refusal leaves nothing behind ----------

    @Test
    void badFormsAreRefusedAndCreateNothing() throws Exception {
        int businessesBefore = count("businesses");
        int usersBefore = count("users");
        jdbc.update("update plans set active = false where code = 'BUSINESS'");

        signup(form("Duka", "Njeri", "0711 009 002", PASSWORD, "GROWTH", false))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TERMS_NOT_ACCEPTED"));
        signup(form("Duka", "Njeri", "12345", PASSWORD, "GROWTH", true))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PHONE"));
        signup(form("Duka", "Njeri", "0711 009 002", "password", "GROWTH", true))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
        signup(form("Duka", "Njeri", "0711 009 002", "0711009002x", "GROWTH", true))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
        signup(form("Duka", "Njeri", "0711 009 002", PASSWORD, "BUSINESS", true))   // retired plan
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("UNKNOWN_PLAN"));
        signup(form("Duka", "Njeri", "0711 009 002", PASSWORD, "GOLD", true))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("UNKNOWN_PLAN"));
        signup(form("  ", "Njeri", "0711 009 002", PASSWORD, "GROWTH", true))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        signup(form("Duka", "Njeri", "0711 009 002", "x".repeat(73), "GROWTH", true))
                .andExpect(status().isBadRequest());

        assertThat(count("businesses")).isEqualTo(businessesBefore);
        assertThat(count("users")).isEqualTo(usersBefore);
        assertThat(count("signup_attempts")).isZero();
    }

    @Test
    void aPhoneNumberWithAnAccountCannotSignUpAgain() throws Exception {
        signedUp(form());
        int businessesBefore = count("businesses");

        signup(form("Another Duka", "Someone Else", "+254711009002", "mandazi-moto-44", "STARTER", true))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PHONE_TAKEN"));
        signup(form("Another Duka", "Someone Else", ADMIN, "mandazi-moto-44", "STARTER", true))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PHONE_TAKEN"));
        assertThat(count("businesses")).isEqualTo(businessesBefore);
    }

    @Test
    void theFormNeedsTheCsrfTokenLikeEveryOtherChange() throws Exception {
        mvc.perform(post(SIGNUP).contentType(MediaType.APPLICATION_JSON).content(form()))
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select count(*) from users where login_identifier = ?", Integer.class, PHONE))
                .isZero();
    }

    // ---------- limits ----------

    @Test
    void oneAddressCanMakeOnlyAFewAccountsADay() throws Exception {
        String ip = "41.90.64.7";
        for (int i = 0; i < SignupService.MAX_PER_ADDRESS - 1; i++) {
            jdbc.update("insert into signup_attempts (ip, created_at) values (?, now() - interval '1 hour')", ip);
        }
        jdbc.update("insert into signup_attempts (ip, created_at) values (?, now() - interval '25 hours')", ip); // too old

        signup(form(), ip).andExpect(status().isCreated());                      // the last one allowed
        signup(form("Second Duka", "Otieno", "0722 009 003", "mandazi-moto-44", "STARTER", true), ip)
                .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("TOO_MANY_SIGNUPS"));
        // another address is not held up
        signup(form("Second Duka", "Otieno", "0722 009 003", "mandazi-moto-44", "STARTER", true), "41.90.64.8")
                .andExpect(status().isCreated());
    }

    @Test
    void signupsPauseWhileTooManyAreWaiting() throws Exception {
        jdbc.update("insert into businesses (name) select 'Waiting ' || g from generate_series(1, ?) g",
                SignupService.MAX_WAITING);
        jdbc.update("update business_subscriptions set state_override = 'PENDING' where business_id in "
                + "(select id from businesses where name like 'Waiting %')");

        signup(form()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SIGNUPS_PAUSED"));
    }

    // ---------- the console ----------

    @Test
    void theConsoleCountsWhoIsWaiting() throws Exception {
        MockHttpSession admin = loginAs(ADMIN, ADMIN_PASSWORD);
        doGet(admin, CLIENTS + "/waiting").andExpect(status().isOk()).andExpect(jsonPath("$.count").value(0));

        MockHttpSession owner = signedUp(form());
        signedUp(form("Second Duka", "Otieno", "0722 009 003", "mandazi-moto-44", "STARTER", true));

        doGet(admin, CLIENTS + "/waiting").andExpect(jsonPath("$.count").value(2));
        doGet(owner, CLIENTS + "/waiting").andExpect(status().isForbidden());
        doGet(null, CLIENTS + "/waiting").andExpect(status().isUnauthorized());
    }

    @Test
    void decliningEndsTheAccountAndSetsThePhoneNumberFree() throws Exception {
        MockHttpSession owner = signedUp(form());
        UUID businessId = businessOf(PHONE);
        MockHttpSession admin = loginAs(ADMIN, ADMIN_PASSWORD);

        doPost(owner, CLIENTS + "/" + businessId + "/decline", "{\"reason\":\"Not my number\"}")
                .andExpect(status().isForbidden());
        doPost(admin, CLIENTS + "/" + businessId + "/decline", "{\"reason\":\"\"}")
                .andExpect(status().isBadRequest());
        doPost(admin, CLIENTS + "/" + businessId + "/decline", "{\"reason\":\"Someone else's number\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.state").value("CANCELLED"))
                .andExpect(jsonPath("$.owners").isEmpty());

        // their session is over, the number signs in to nothing, and the history keeps who it was
        doGet(owner, "/api/v1/me").andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("select count(*) from users where login_identifier = ?", Integer.class, PHONE)).isZero();
        String details = jdbc.queryForObject("select details::text from platform_events where business_id = ? "
                + "and kind = 'CLIENT_DECLINED'", String.class, businessId);
        assertThat(details).contains(PHONE).contains("Someone else's number").contains("Njeri Wambui");

        // a declined signup has nobody left to switch back on
        doPost(admin, CLIENTS + "/" + businessId + "/reactivate", null)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_OWNER"));

        // the real owner of the number can now sign up
        signedUp(form("Njeri's Real Duka", "Njeri Wambui", "0711 009 002", "mandazi-moto-44", "STARTER", true));
        doPost(admin, CLIENTS + "/" + businessId + "/decline", "{\"reason\":\"again\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_PENDING"));
    }

    @Test
    void decliningNeverTouchesSomeoneWhoBelongsElsewhere() throws Exception {
        // a waiting client whose owner also owns a running business (set up by hand: signup always makes a new person)
        User person = newUser("Kamau", "+254733009004", PASSWORD);
        Business running = businesses.save(new Business("Kamau Hardware"));
        Business waiting = businesses.save(new Business("Kamau Second"));
        businessMemberships.save(new BusinessMembership(running.getId(), person.getId(), Role.OWNER));
        businessMemberships.save(new BusinessMembership(waiting.getId(), person.getId(), Role.OWNER));
        em.flush();
        subscription(waiting, "PENDING", null, null, false);

        doPost(loginAs(ADMIN, ADMIN_PASSWORD), CLIENTS + "/" + waiting.getId() + "/decline", "{\"reason\":\"Duplicate\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.summary.state").value("CANCELLED"));

        loginAs("+254733009004", PASSWORD);                                       // still theirs, still working
    }
}

package com.dukaclose.api.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.auth.User;
import com.dukaclose.api.support.AbstractApiTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/** The owner's Staff page: list, reset a password, deactivate and reactivate, and who may do it. */
class StaffApiTest extends AbstractApiTest {

    static final String OWNER = "+254700003001";
    static final String OTIENO = "+254700003002";
    static final String BARAKA = "+254700003003";
    static final String RIVAL = "+254700003009";
    static final String PASSWORD = "kahawa-tamu-9";
    static final String TEMPORARY = "muda-mfupi-42";

    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    Business business, rival;
    User owner, otieno, baraka, rivalOwner;

    @BeforeEach
    void world() {
        business = businesses.save(new Business("Duka Yetu"));
        Shop kikuyu = shops.save(new Shop(business.getId(), "Kikuyu"));
        owner = newUser("Akinyi", OWNER, PASSWORD);
        businessMemberships.save(new BusinessMembership(business.getId(), owner.getId(), Role.OWNER));
        otieno = newUser("Otieno", OTIENO, PASSWORD);
        shopMemberships.save(new ShopMembership(kikuyu.getId(), otieno.getId(), Role.CASHIER));

        rival = businesses.save(new Business("Rival Traders"));
        Shop rivalShop = shops.save(new Shop(rival.getId(), "Rival Main"));
        rivalOwner = newUser("Rival", RIVAL, PASSWORD);
        businessMemberships.save(new BusinessMembership(rival.getId(), rivalOwner.getId(), Role.OWNER));

        // Baraka works for both businesses
        baraka = newUser("Baraka", BARAKA, PASSWORD);
        shopMemberships.save(new ShopMembership(kikuyu.getId(), baraka.getId(), Role.CASHIER));
        shopMemberships.save(new ShopMembership(rivalShop.getId(), baraka.getId(), Role.CASHIER));
    }

    private String staffUrl(Business b) {
        return "/api/v1/businesses/" + b.getId() + "/cashiers";
    }

    private String actionUrl(Business b, UUID userId, String action) {
        return staffUrl(b) + "/" + userId + "/" + action;
    }

    private ResultActions reset(MockHttpSession session, Business b, UUID userId, String password) throws Exception {
        return doPost(session, actionUrl(b, userId, "reset-password"), "{\"newPassword\":\"%s\"}".formatted(password));
    }

    private ResultActions login(String phone, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"%s\",\"password\":\"%s\"}".formatted(phone, password)));
    }

    /**
     * In production the owner's request commits before the cashier's next request arrives. Here every request shares
     * the test's one transaction, so write the change out as that commit would: the session guard reads the database.
     */
    private void committed() {
        em.flush();
    }

    private List<String> changeKinds(UUID userId) {
        return jdbc.queryForList("select kind from change_events where entity_id = ? and business_id = ? order by seq",
                String.class, userId, business.getId());
    }

    // ---------- the list ----------

    @Test
    void theOwnerSeesTheirStaffWithOnlyTheirOwnShops() throws Exception {
        doGet(loginAs(OWNER, PASSWORD), staffUrl(business)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].displayName").value("Baraka"))
                .andExpect(jsonPath("$[0].shops.length()").value(1))
                .andExpect(jsonPath("$[0].shops[0].name").value("Kikuyu"))
                .andExpect(jsonPath("$[1].displayName").value("Otieno"))
                .andExpect(jsonPath("$[1].phone").value(OTIENO))
                .andExpect(jsonPath("$[1].active").value(true))
                .andExpect(jsonPath("$[1].mustChangePassword").value(false));
    }

    @Test
    void staffPagesNeedSignIn() throws Exception {
        doGet(null, staffUrl(business)).andExpect(status().isUnauthorized());
    }

    // ---------- who may manage staff ----------

    @Test
    void aCashierCannotSeeOrManageStaff() throws Exception {
        MockHttpSession cashier = loginAs(OTIENO, PASSWORD);

        doGet(cashier, staffUrl(business)).andExpect(status().isForbidden());
        reset(cashier, business, baraka.getId(), TEMPORARY).andExpect(status().isForbidden());
        doPost(cashier, actionUrl(business, baraka.getId(), "deactivate"), null).andExpect(status().isForbidden());
    }

    @Test
    void anotherOwnerCannotSeeOrManageMyStaff() throws Exception {
        MockHttpSession stranger = loginAs(RIVAL, PASSWORD);

        doGet(stranger, staffUrl(business)).andExpect(status().isForbidden());
        reset(stranger, business, otieno.getId(), TEMPORARY).andExpect(status().isForbidden());
        reset(stranger, rival, otieno.getId(), TEMPORARY).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CASHIER_NOT_FOUND"));
        doPost(stranger, actionUrl(rival, otieno.getId(), "deactivate"), null).andExpect(status().isNotFound());

        login(OTIENO, PASSWORD).andExpect(status().isOk());                       // untouched
    }

    @Test
    void someoneWhoAlsoWorksForAnotherBusinessCannotBeResetOrSwitchedOff() throws Exception {
        MockHttpSession session = loginAs(OWNER, PASSWORD);

        reset(session, business, baraka.getId(), TEMPORARY).andExpect(status().isNotFound());
        doPost(session, actionUrl(business, baraka.getId(), "deactivate"), null).andExpect(status().isNotFound());

        login(BARAKA, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void anOwnerIsNeverTreatedAsStaff() throws Exception {
        MockHttpSession session = loginAs(OWNER, PASSWORD);

        reset(session, business, owner.getId(), TEMPORARY).andExpect(status().isNotFound());
        doPost(session, actionUrl(business, owner.getId(), "deactivate"), null).andExpect(status().isNotFound());
    }

    // ---------- resetting a password ----------

    @Test
    void aResetEndsTheirSessionsAndTheNewPasswordIsOnlyGoodForChoosingTheirOwn() throws Exception {
        MockHttpSession cashier = loginAs(OTIENO, PASSWORD);

        reset(loginAs(OWNER, PASSWORD), business, otieno.getId(), TEMPORARY).andExpect(status().isNoContent());
        committed();

        doGet(cashier, "/api/v1/me").andExpect(status().isUnauthorized());
        login(OTIENO, PASSWORD).andExpect(status().isUnauthorized());
        MockHttpSession fresh = loginAs(OTIENO, TEMPORARY);
        doGet(fresh, "/api/v1/me").andExpect(jsonPath("$.user.mustChangePassword").value(true));
        doGet(fresh, "/api/v1/shops").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
    }

    @Test
    void aResetPasswordMustFollowTheRules() throws Exception {
        MockHttpSession session = loginAs(OWNER, PASSWORD);

        reset(session, business, otieno.getId(), "password123").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
        reset(session, business, otieno.getId(), "short").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        login(OTIENO, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void aResetLiftsALockout() throws Exception {
        for (int i = 0; i < 5; i++) {
            login(OTIENO, "forgotten-it-" + i).andExpect(status().isUnauthorized());
        }
        login(OTIENO, PASSWORD).andExpect(status().isTooManyRequests());

        reset(loginAs(OWNER, PASSWORD), business, otieno.getId(), TEMPORARY).andExpect(status().isNoContent());

        login(OTIENO, TEMPORARY).andExpect(status().isOk());
    }

    // ---------- switching someone off and on ----------

    @Test
    void deactivatingEndsTheirSessionAndBlocksSignIn() throws Exception {
        MockHttpSession cashier = loginAs(OTIENO, PASSWORD);
        MockHttpSession session = loginAs(OWNER, PASSWORD);

        doPost(session, actionUrl(business, otieno.getId(), "deactivate"), null).andExpect(status().isNoContent());
        committed();

        doGet(cashier, "/api/v1/me").andExpect(status().isUnauthorized());
        login(OTIENO, PASSWORD).andExpect(status().isUnauthorized());
        doGet(session, staffUrl(business)).andExpect(jsonPath("$[1].active").value(false));
    }

    @Test
    void reactivatingLetsThemSignInAgain() throws Exception {
        MockHttpSession session = loginAs(OWNER, PASSWORD);
        doPost(session, actionUrl(business, otieno.getId(), "deactivate"), null).andExpect(status().isNoContent());

        doPost(session, actionUrl(business, otieno.getId(), "activate"), null).andExpect(status().isNoContent());

        login(OTIENO, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void repeatingAnActionIsHarmlessAndLoggedOnce() throws Exception {
        MockHttpSession session = loginAs(OWNER, PASSWORD);

        doPost(session, actionUrl(business, otieno.getId(), "deactivate"), null).andExpect(status().isNoContent());
        doPost(session, actionUrl(business, otieno.getId(), "deactivate"), null).andExpect(status().isNoContent());
        doPost(session, actionUrl(business, otieno.getId(), "activate"), null).andExpect(status().isNoContent());
        doPost(session, actionUrl(business, otieno.getId(), "activate"), null).andExpect(status().isNoContent());

        assertThat(changeKinds(otieno.getId())).containsExactly("CASHIER_DEACTIVATED", "CASHIER_REACTIVATED");
    }

    @Test
    void everyStaffActionIsInTheHistoryUnderTheOwnersNameAndWithoutThePassword() throws Exception {
        MockHttpSession session = loginAs(OWNER, PASSWORD);
        reset(session, business, otieno.getId(), TEMPORARY).andExpect(status().isNoContent());
        doPost(session, actionUrl(business, otieno.getId(), "deactivate"), null).andExpect(status().isNoContent());

        assertThat(changeKinds(otieno.getId())).containsExactly("CASHIER_PASSWORD_RESET", "CASHIER_DEACTIVATED");
        assertThat(jdbc.queryForList("select distinct actor_id from change_events where entity_id = ?", UUID.class,
                otieno.getId())).containsExactly(owner.getId());
        assertThat(jdbc.queryForList("select coalesce(after_state::text, '') from change_events where entity_id = ?",
                String.class, otieno.getId())).noneMatch(state -> state.contains(TEMPORARY));
    }
}

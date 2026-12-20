package com.dukaclose.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.business.Business;
import com.dukaclose.api.business.BusinessMembership;
import com.dukaclose.api.business.Role;
import com.dukaclose.api.business.Shop;
import com.dukaclose.api.support.AbstractApiTest;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** Changing your own password, signing out, and the temporary-password rule. */
class ChangePasswordApiTest extends AbstractApiTest {

    static final String PHONE = "+254700002001";
    static final String PASSWORD = "kahawa-tamu-9";
    static final String NEW_PASSWORD = "chai-ya-asubuhi-4";
    static final String CHANGE = "/api/v1/auth/change-password";

    @Autowired JdbcTemplate jdbc;

    Business business;
    User owner;

    @BeforeEach
    void world() {
        business = businesses.save(new Business("Duka Yetu"));
        shops.save(new Shop(business.getId(), "Kikuyu"));
        owner = newUser("Akinyi", PHONE, PASSWORD);
        businessMemberships.save(new BusinessMembership(business.getId(), owner.getId(), Role.OWNER));
    }

    private static String change(String current, String next) {
        return "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next);
    }

    private ResultActions login(String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"%s\",\"password\":\"%s\"}".formatted(PHONE, password)));
    }

    // ---------- changing it ----------

    @Test
    void changingThePasswordKeepsThisSessionAndEndsEveryOther() throws Exception {
        MockHttpSession here = loginAs(PHONE, PASSWORD);
        MockHttpSession elsewhere = loginAs(PHONE, PASSWORD);

        doPost(here, CHANGE, change(PASSWORD, NEW_PASSWORD)).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(false));

        doGet(here, "/api/v1/me").andExpect(status().isOk());
        doGet(elsewhere, "/api/v1/me").andExpect(status().isUnauthorized());
    }

    @Test
    void theNewPasswordWorksAndTheOldOneNoLongerDoes() throws Exception {
        doPost(loginAs(PHONE, PASSWORD), CHANGE, change(PASSWORD, NEW_PASSWORD)).andExpect(status().isOk());

        login(PASSWORD).andExpect(status().isUnauthorized());
        login(NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void aWrongCurrentPasswordIsRefusedAndNothingChanges() throws Exception {
        MockHttpSession session = loginAs(PHONE, PASSWORD);

        doPost(session, CHANGE, change("not-my-password", NEW_PASSWORD)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WRONG_PASSWORD"));

        doGet(session, "/api/v1/me").andExpect(status().isOk());
        login(PASSWORD).andExpect(status().isOk());
    }

    @Test
    void theSamePasswordAgainIsRefused() throws Exception {
        doPost(loginAs(PHONE, PASSWORD), CHANGE, change(PASSWORD, PASSWORD)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SAME_PASSWORD"));
    }

    @Test
    void aWeakNewPasswordIsRefused() throws Exception {
        doPost(loginAs(PHONE, PASSWORD), CHANGE, change(PASSWORD, "password123")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
    }

    @Test
    void aTooShortNewPasswordFailsValidation() throws Exception {
        doPost(loginAs(PHONE, PASSWORD), CHANGE, change(PASSWORD, "short")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void fiveWrongCurrentPasswordsLockPasswordChangesButNotTheSession() throws Exception {
        MockHttpSession session = loginAs(PHONE, PASSWORD);
        for (int i = 0; i < 5; i++) {
            doPost(session, CHANGE, change("guess-number-" + i, NEW_PASSWORD)).andExpect(status().isBadRequest());
        }

        doPost(session, CHANGE, change(PASSWORD, NEW_PASSWORD)).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"));
        doGet(session, "/api/v1/me").andExpect(status().isOk());
    }

    @Test
    void theChangeIsInTheHistoryWithoutThePassword() throws Exception {
        doPost(loginAs(PHONE, PASSWORD), CHANGE, change(PASSWORD, NEW_PASSWORD)).andExpect(status().isOk());

        List<String> rows = jdbc.queryForList("select kind || ' ' || coalesce(after_state::text, '') from change_events "
                + "where entity_id = ? and actor_id = ?", String.class, owner.getId(), owner.getId());
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0)).startsWith("PASSWORD_CHANGED").contains("Akinyi")
                .doesNotContain(NEW_PASSWORD).doesNotContain(PASSWORD).doesNotContain("700002001");
    }

    // ---------- sessions ----------

    @Test
    void signingOutEndsTheSession() throws Exception {
        MockHttpSession session = loginAs(PHONE, PASSWORD);

        doPost(session, "/api/v1/auth/logout", null).andExpect(status().isNoContent());

        doGet(session, "/api/v1/me").andExpect(status().isUnauthorized());
    }

    @Test
    void signingInGivesANewSessionId() throws Exception {
        MockHttpSession before = new MockHttpSession();
        String oldId = before.getId();

        MvcResult result = mvc.perform(post("/api/v1/auth/login").with(csrf()).session(before)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"%s\",\"password\":\"%s\"}".formatted(PHONE, PASSWORD)))
                .andExpect(status().isOk()).andReturn();

        assertThat(result.getRequest().getSession(false).getId()).isNotEqualTo(oldId);
    }

    @Test
    void aDeactivatedPersonIsSignedOutAtOnceAndCannotSignInAgain() throws Exception {
        MockHttpSession session = loginAs(PHONE, PASSWORD);

        owner.deactivate();
        users.saveAndFlush(owner);

        doGet(session, "/api/v1/me").andExpect(status().isUnauthorized());
        login(PASSWORD).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    // ---------- a temporary password ----------

    @Test
    void aTemporaryPasswordAllowsNothingButChoosingANewOne() throws Exception {
        owner.requirePasswordChange();
        users.saveAndFlush(owner);
        MockHttpSession session = loginAs(PHONE, PASSWORD);

        doGet(session, "/api/v1/me").andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(true));
        doGet(session, "/api/v1/shops").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        doPost(session, "/api/v1/shops", "{\"businessId\":\"%s\",\"name\":\"Ruiru\"}".formatted(business.getId()))
                .andExpect(status().isForbidden());

        doPost(session, CHANGE, change(PASSWORD, NEW_PASSWORD)).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(false));
        doGet(session, "/api/v1/shops").andExpect(status().isOk());
    }

    @Test
    void someoneWithATemporaryPasswordCanStillSignOut() throws Exception {
        owner.requirePasswordChange();
        users.saveAndFlush(owner);
        MockHttpSession session = loginAs(PHONE, PASSWORD);

        doPost(session, "/api/v1/auth/logout", null).andExpect(status().isNoContent());
        doGet(session, "/api/v1/me").andExpect(status().isUnauthorized());
    }
}

package com.dukaclose.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.support.AbstractApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** Sign-in lockout: five failures per phone and thirty per address in fifteen minutes. */
class LoginLockoutApiTest extends AbstractApiTest {

    static final String PHONE = "+254700001001";
    static final String PASSWORD = "kahawa-tamu-9";
    static final String OTHER_PHONE = "+254700001002";
    static final String IP = "10.20.30.40";

    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void world() {
        newUser("Akinyi", PHONE, PASSWORD);
        newUser("Baraka", OTHER_PHONE, PASSWORD);
    }

    private ResultActions login(String identifier, String password, String ip) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").with(csrf())
                .with(request -> { request.setRemoteAddr(ip); return request; })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"%s\",\"password\":\"%s\"}".formatted(identifier, password)));
    }

    private void fail(int times, String identifier, String ip) throws Exception {
        for (int i = 0; i < times; i++) {
            login(identifier, "not-the-password", ip).andExpect(status().isUnauthorized());
        }
    }

    private void pastFailures(int count, String identifier, int minutesAgo) {
        for (int i = 0; i < count; i++) {
            jdbc.update("insert into login_failures (identifier, ip, created_at) values (?, ?, now() - make_interval(mins => ?))",
                    identifier, IP, minutesAgo);
        }
    }

    @Test
    void aWrongPasswordAndAnUnknownPhoneGetTheSameAnswer() throws Exception {
        login(PHONE, "not-the-password", IP).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid phone or password"));
        login("+254799999999", "not-the-password", IP).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid phone or password"));
    }

    @Test
    void fourFailuresStillLetTheRightPasswordIn() throws Exception {
        fail(4, PHONE, IP);
        login(PHONE, PASSWORD, IP).andExpect(status().isOk());
    }

    @Test
    void fiveFailuresLockThePhoneEvenForTheRightPassword() throws Exception {
        fail(5, PHONE, IP);

        login(PHONE, PASSWORD, IP).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"));
    }

    @Test
    void aSuccessfulSignInStartsTheCountAgain() throws Exception {
        fail(4, PHONE, IP);
        login(PHONE, PASSWORD, IP).andExpect(status().isOk());
        fail(4, PHONE, IP);
        login(PHONE, PASSWORD, IP).andExpect(status().isOk());
    }

    @Test
    void attemptsWhileLockedDoNotStretchTheLock() throws Exception {
        fail(5, PHONE, IP);
        for (int i = 0; i < 3; i++) {
            login(PHONE, "not-the-password", IP).andExpect(status().isTooManyRequests());
        }
        assertThat(jdbc.queryForObject("select count(*) from login_failures where identifier = ?", Integer.class, PHONE))
                .isEqualTo(5);
    }

    @Test
    void theLockBelongsToOnePhoneOnly() throws Exception {
        fail(5, PHONE, IP);
        login(OTHER_PHONE, PASSWORD, IP).andExpect(status().isOk());
    }

    @Test
    void everyWayOfWritingTheNumberSharesOneCount() throws Exception {
        fail(3, "0700001001", IP);
        fail(2, "254700001001", IP);
        login(PHONE, PASSWORD, IP).andExpect(status().isTooManyRequests());
    }

    @Test
    void unknownNumbersLockExactlyLikeRealOnes() throws Exception {
        fail(5, "+254799000000", IP);
        login("+254799000000", "anything", IP).andExpect(status().isTooManyRequests());
    }

    @Test
    void thirtyFailuresFromOneAddressLockThatAddressOnly() throws Exception {
        for (int i = 0; i < 30; i++) {
            fail(1, "+2547990000%02d".formatted(i), "10.1.1.1");              // a different phone each time
        }
        login(PHONE, PASSWORD, "10.1.1.1").andExpect(status().isTooManyRequests());
        login(PHONE, PASSWORD, "10.2.2.2").andExpect(status().isOk());
    }

    @Test
    void retryAfterSaysWhenTheOldestFailureLeavesTheWindow() throws Exception {
        pastFailures(5, PHONE, 10);                                          // the window is 15 minutes: 5 left

        MvcResult result = login(PHONE, PASSWORD, IP).andExpect(status().isTooManyRequests()).andReturn();

        long retryAfter = Long.parseLong(result.getResponse().getHeader("Retry-After"));
        assertThat(retryAfter).isBetween(280L, 301L);
        assertThat(result.getResponse().getContentAsString()).contains("Try again in 5 minutes.");
    }

    @Test
    void failuresOlderThanTheWindowAreForgotten() throws Exception {
        pastFailures(5, PHONE, 16);
        login(PHONE, PASSWORD, IP).andExpect(status().isOk());
    }
}

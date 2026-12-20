package com.dukaclose.api.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.business.Business;
import com.dukaclose.api.business.BusinessMembership;
import com.dukaclose.api.business.Role;
import com.dukaclose.api.support.AbstractApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Every request gets an id; every error is a plain message with a code, never an internal detail. */
class RequestIdAndErrorsApiTest extends AbstractApiTest {

    static final String UUID_PATTERN = "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$";
    static final String PHONE = "+254700005001";
    static final String PASSWORD = "kahawa-tamu-9";

    @Autowired RequestContextFilter requestContextFilter;

    Business business;

    /** The shared test client has only the security filters: this class needs the request-id filter in front. */
    @BeforeEach
    @Override
    protected void buildMockMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(requestContextFilter).apply(springSecurity()).build();
    }

    @BeforeEach
    void world() {
        business = businesses.save(new Business("Duka Yetu"));
        businessMemberships.save(new BusinessMembership(business.getId(), newUser("Akinyi", PHONE, PASSWORD).getId(),
                Role.OWNER));
    }

    // ---------- request ids ----------

    @Test
    void everyAnswerCarriesARequestId() throws Exception {
        mvc.perform(get("/api/v1/ping")).andExpect(header().string("X-Request-Id", matchesPattern(UUID_PATTERN)));
        mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Request-Id", matchesPattern(UUID_PATTERN)));
    }

    @Test
    void aSafeIdFromTheCallerIsKept() throws Exception {
        mvc.perform(get("/api/v1/ping").header("X-Request-Id", "app-1234.trace_9"))
                .andExpect(header().string("X-Request-Id", "app-1234.trace_9"));
    }

    @Test
    void anUnsafeIdIsReplacedSoItCanNeverForgeALogLine() throws Exception {
        for (String bad : new String[]{"abc", "x".repeat(65), "good-id-1\nFORGED LINE", "has spaces in it", "<script>x"}) {
            mvc.perform(get("/api/v1/ping").header("X-Request-Id", bad))
                    .andExpect(header().string("X-Request-Id", matchesPattern(UUID_PATTERN)));
        }
    }

    @Test
    void theIdAndTheUserAreClearedOnceTheRequestIsDone() throws Exception {
        MockHttpSession session = loginAs(PHONE, PASSWORD);

        doGet(session, "/api/v1/me").andExpect(status().isOk());

        // the thread goes back to the pool: the next request must not inherit this one's id or user
        assertThat(MDC.get(RequestContextFilter.REQUEST_ID)).isNull();
        assertThat(MDC.get(RequestContextFilter.USER_ID)).isNull();
    }

    // ---------- errors seen through the API ----------

    @Test
    void brokenJsonIsAPlainBadRequest() throws Exception {
        doPost(loginAs(PHONE, PASSWORD), "/api/v1/shops", "{not json").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void aMissingFieldNamesTheField() throws Exception {
        doPost(loginAs(PHONE, PASSWORD), "/api/v1/shops", "{\"businessId\":\"%s\",\"name\":\"\"}".formatted(business.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value(containsString("name")));
    }

    @Test
    void aBadIdInTheAddressIsABadRequestNotACrash() throws Exception {
        doGet(loginAs(PHONE, PASSWORD), "/api/v1/shops/not-a-uuid").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value(containsString("shopId")));
    }

    @Test
    void anUnknownAddressIsNotFound() throws Exception {
        doGet(loginAs(PHONE, PASSWORD), "/api/v1/no-such-thing").andExpect(status().isNotFound());
    }

    // ---------- errors that are hard to cause on purpose ----------

    @Test
    void anUnexpectedFailureGivesAReferenceAndHidesTheDetail() {
        MDC.put(RequestContextFilter.REQUEST_ID, "req-12345678");
        try {
            ResponseEntity<ApiError> answer = new GlobalExceptionHandler()
                    .unexpected(new IllegalStateException("password=hunter2 in insert into users ..."));

            assertThat(answer.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(answer.getBody().code()).isEqualTo("INTERNAL_ERROR");
            assertThat(answer.getBody().message()).contains("req-12345678").doesNotContain("hunter2").doesNotContain("insert");
        } finally {
            MDC.remove(RequestContextFilter.REQUEST_ID);
        }
    }

    @Test
    void aBusyDatabaseSaysTryAgainShortly() {
        ResponseEntity<ApiError> answer = new GlobalExceptionHandler()
                .busy(new PessimisticLockingFailureException("could not obtain lock on row in relation shop_days"));

        assertThat(answer.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(answer.getHeaders().getFirst("Retry-After")).isEqualTo("2");
        assertThat(answer.getBody().code()).isEqualTo("SERVER_BUSY");
        assertThat(answer.getBody().message()).doesNotContain("shop_days");
    }

    @Test
    void aRefusedWriteNeverEchoesTheDatabaseMessage() {
        ResponseEntity<ApiError> answer = new GlobalExceptionHandler().integrity(new DataIntegrityViolationException(
                "duplicate key value violates unique constraint \"uq_users_login\" Key (login_identifier)=(+254711111111)"));

        assertThat(answer.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(answer.getBody().code()).isEqualTo("CONFLICT");
        assertThat(answer.getBody().message()).doesNotContain("254711111111").doesNotContain("uq_users_login");
    }
}

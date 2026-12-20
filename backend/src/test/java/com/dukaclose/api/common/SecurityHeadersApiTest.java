package com.dukaclose.api.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;

import com.dukaclose.api.business.Business;
import com.dukaclose.api.business.BusinessMembership;
import com.dukaclose.api.business.Role;
import com.dukaclose.api.support.AbstractApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/** Response headers that protect the browser, and the CSRF rule for anything that changes data. */
class SecurityHeadersApiTest extends AbstractApiTest {

    private static void protective(ResultActions result) throws Exception {
        result.andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Cache-Control", containsString("no-store")));
    }

    @Test
    void everyAnswerCarriesTheProtectiveHeaders() throws Exception {
        protective(mvc.perform(get("/api/v1/ping")).andExpect(status().isOk()));
    }

    @Test
    void refusalsCarryThemToo() throws Exception {
        protective(mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized()));
    }

    @Test
    void strictTransportSecurityIsSentOverHttpsOnly() throws Exception {
        mvc.perform(get("/api/v1/ping").secure(true))
                .andExpect(header().string("Strict-Transport-Security", containsString("max-age=31536000")));
        mvc.perform(get("/api/v1/ping")).andExpect(header().doesNotExist("Strict-Transport-Security"));
    }

    @Test
    void aChangeWithoutTheCsrfTokenIsRefused() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"+254700004001\",\"password\":\"kahawa-tamu-9\"}"))
                .andExpect(status().isForbidden());

        Business business = businesses.save(new Business("Duka Yetu"));
        businessMemberships.save(new BusinessMembership(business.getId(),
                newUser("Akinyi", "+254700004001", "kahawa-tamu-9").getId(), Role.OWNER));
        MockHttpSession session = loginAs("+254700004001", "kahawa-tamu-9");

        mvc.perform(post("/api/v1/shops").session(session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessId\":\"%s\",\"name\":\"Ruiru\"}".formatted(business.getId())))
                .andExpect(status().isForbidden());
    }
}

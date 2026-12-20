package com.dukaclose.api.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.support.AbstractApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

/** Health is public and says only UP or DOWN; every other management endpoint stays hidden. */
class HealthEndpointApiTest extends AbstractApiTest {

    @Test
    void healthIsPublicAndRevealsNoDetails() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist())
                .andExpect(jsonPath("$.details").doesNotExist());
    }

    @Test
    void theContainerProbesAnswer() throws Exception {
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void pingIsPublic() throws Exception {
        mvc.perform(get("/api/v1/ping")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void noOtherManagementEndpointExistsEvenWhenSignedIn() throws Exception {
        for (String path : new String[]{"/actuator/env", "/actuator/beans", "/actuator/heapdump", "/actuator/loggers"}) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
        newUser("Akinyi", "+254700006001", "kahawa-tamu-9");
        MockHttpSession session = loginAs("+254700006001", "kahawa-tamu-9");
        for (String path : new String[]{"/actuator/env", "/actuator/beans", "/actuator/heapdump", "/actuator/loggers"}) {
            doGet(session, path).andExpect(status().isNotFound());
        }
    }
}

package com.dukaclose.api.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import com.dukaclose.api.auth.User;
import com.dukaclose.api.auth.UserRepository;
import com.dukaclose.api.business.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@Transactional
@ActiveProfiles("test")

public abstract class AbstractApiTest {

    @Autowired protected WebApplicationContext context;
    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected UserRepository users;
    @Autowired protected BusinessRepository businesses;
    @Autowired protected ShopRepository shops;
    @Autowired protected BusinessMembershipRepository businessMemberships;
    @Autowired protected ShopMembershipRepository shopMemberships;
    @Autowired private JdbcTemplate supportJdbc;
    @PersistenceContext private EntityManager supportEm;

    protected MockMvc mvc;

    @BeforeEach
    protected void buildMockMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context)

                .apply(springSecurity())
                .alwaysDo(org.springframework.test.web.servlet.result.MockMvcResultHandlers.print())
                .build();
    }

    /** Puts a business on a plan. A new business starts on the Starter trial, which allows one shop. */
    protected void onPlan(Business business, String planCode) {
        supportEm.flush();                                    // the subscription row is made by the business insert
        supportJdbc.update("update business_subscriptions set plan_id = (select id from plans where code = ?) "
                + "where business_id = ?", planCode, business.getId());
    }

    /** Sets a business's subscription by hand. override: null, PENDING, SUSPENDED or CANCELLED. */
    protected void subscription(Business business, String override, LocalDate trialEndsOn, LocalDate paidUntil,
                                boolean billingExempt) {
        supportEm.flush();
        supportJdbc.update("update business_subscriptions set state_override = ?, trial_ends_on = ?, paid_until = ?, "
                + "billing_exempt = ? where business_id = ?", override, trialEndsOn, paidUntil, billingExempt, business.getId());
    }

    protected User newUser(String name, String phone, String password) {
        return users.save(new User(name, phone, passwordEncoder.encode(password)));
    }

    protected MockHttpSession loginAs(String phone, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"%s\",\"password\":\"%s\"}".formatted(phone, password)))
                .andReturn();
        assertThat(result.getResponse().getStatus()).as("login as " + phone).isEqualTo(200);
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    protected ResultActions doGet(MockHttpSession session, String url) throws Exception {
        return send(get(url), session);
    }

    protected ResultActions doPost(MockHttpSession session, String url, String json) throws Exception {
        MockHttpServletRequestBuilder request = post(url).with(csrf());
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return send(request, session);
    }

    protected ResultActions doDelete(MockHttpSession session, String url) throws Exception {
        return send(delete(url).with(csrf()), session);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, MockHttpSession session) throws Exception {
        if (session != null) {
            request.session(session);
        }
        return mvc.perform(request);
    }
    protected ResultActions doPut(MockHttpSession session, String url, String json) throws Exception {
        MockHttpServletRequestBuilder request = put(url).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json);
        return send(request, session);
    }

    protected ResultActions doPostWithKey(MockHttpSession session, String url, String idempotencyKey, String json)
            throws Exception {
        MockHttpServletRequestBuilder request = post(url).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json);
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        return send(request, session);
    }
}
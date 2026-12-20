package com.dukaclose.api.concurrency;

import static org.assertj.core.api.Assertions.assertThat;

import com.dukaclose.api.auth.User;
import com.dukaclose.api.business.Business;
import com.dukaclose.api.business.BusinessMembership;
import com.dukaclose.api.business.CreateShopRequest;
import com.dukaclose.api.business.Role;
import com.dukaclose.api.business.ShopService;
import com.dukaclose.api.support.AbstractConcurrencyTest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Shops added at the same moment can never take a client past their plan's limit. */
class PlanLimitConcurrencyTest extends AbstractConcurrencyTest {

    @Autowired ShopService shopService;

    private List<Outcome<Object>> addShopsAtOnce(String planCode, int attempts) throws Exception {
        Business business = businesses.save(new Business("Plan " + planCode));
        User owner = users.save(new User("Owner", "+254700099001", "hash"));   // the harness empties the database before each test
        businessMemberships.save(new BusinessMembership(business.getId(), owner.getId(), Role.OWNER));
        jdbc.update("update business_subscriptions set plan_id = (select id from plans where code = ?) where business_id = ?",
                planCode, business.getId());

        List<Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < attempts; i++) {
            String name = "Shop " + i;
            tasks.add(() -> shopService.create(owner.getId(), new CreateShopRequest(business.getId(), name)));
        }
        List<Outcome<Object>> outcomes = race(tasks);
        assertThat(rows("select count(*) from shops where business_id = ?", business.getId()))
                .as("shops saved on " + planCode).isEqualTo(countCode(outcomes, "OK"));
        return outcomes;
    }

    @Test
    void sixAtOnceOnAOneShopPlanGiveExactlyOneShop() throws Exception {
        List<Outcome<Object>> outcomes = addShopsAtOnce("STARTER", 6);

        assertThat(countCode(outcomes, "OK")).as(codes(outcomes).toString()).isEqualTo(1);
        assertThat(countCode(outcomes, "PLAN_LIMIT")).isEqualTo(5);
    }

    @Test
    void sixAtOnceOnAThreeShopPlanGiveExactlyThree() throws Exception {
        List<Outcome<Object>> outcomes = addShopsAtOnce("GROWTH", 6);

        assertThat(countCode(outcomes, "OK")).as(codes(outcomes).toString()).isEqualTo(3);
        assertThat(countCode(outcomes, "PLAN_LIMIT")).isEqualTo(3);
    }
}

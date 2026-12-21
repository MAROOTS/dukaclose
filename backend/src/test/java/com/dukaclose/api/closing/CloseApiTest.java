package com.dukaclose.api.closing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.support.AbstractDayApiTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Closing the day: the checks before it, what it freezes, and that it happens exactly once. */
class CloseApiTest extends AbstractDayApiTest {

    /** Float KSh 200 and one cash sale of KSh 380: the drawer should hold KSh 580. */
    private void ordinaryDay() throws Exception {
        openDay(cashierSession, 20000).andExpect(status().isCreated());
        sale(cashierSession, line(sugar, "2"), pay("CASH", 38000));
    }

    @Test
    void aBalancedDrawerClosesTheDayAndFreezesWhatItSaw() throws Exception {
        ordinaryDay();

        close(ownerSession, countId(ownerSession, 58000), null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.businessDate").value(DAY1.toString()))
                .andExpect(jsonPath("$.shopName").value("Kikuyu"))
                .andExpect(jsonPath("$.closedByName").value("Akinyi"))
                .andExpect(jsonPath("$.countedMinor").value(58000))
                .andExpect(jsonPath("$.expectedMinor").value(58000))
                .andExpect(jsonPath("$.differenceMinor").value(0))
                .andExpect(jsonPath("$.salesTotalMinor").value(38000))
                .andExpect(jsonPath("$.snapshot.sales.totalMinor").value(38000))
                .andExpect(jsonPath("$.snapshot.drawer.countedMinor").value(58000))
                .andExpect(jsonPath("$.snapshot.drawer.countCurrent").value(true));

        doGet(cashierSession, currentDayUrl()).andExpect(jsonPath("$.openDay").doesNotExist());
        sell(cashierSession, line(soda, "1"), pay("CASH", 5000)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NO_OPEN_DAY"));
        money(cashierSession, "LUNCH", "CASH", 1000).andExpect(status().isConflict());
        count(cashierSession, 58000).andExpect(status().isConflict());
    }

    @Test
    void theClosedDayCanBeReadBackExactlyAsItWas() throws Exception {
        ordinaryDay();
        closeTheDay();
        price(sugar, 25000);                                       // later changes never rewrite a closed day

        doGet(ownerSession, shopUrl() + "/closes/" + DAY1).andExpect(status().isOk())
                .andExpect(jsonPath("$.countedMinor").value(58000))
                .andExpect(jsonPath("$.snapshot.stock.itemsSold[0].totalMinor").value(38000))
                .andExpect(jsonPath("$.snapshot.profit.grossProfitMinor").value(14000));     // 380 - 2 kg at 120
        doGet(cashierSession, shopUrl() + "/closes").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].businessDate").value(DAY1.toString()))
                .andExpect(jsonPath("$.items[0].salesTotalMinor").value(38000));
        doGet(ownerSession, shopUrl() + "/closes/" + DAY1.minusDays(1)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLOSE_NOT_FOUND"));
    }

    @Test
    void aShortOrOverDrawerNeedsANote() throws Exception {
        ordinaryDay();
        String short10 = countId(cashierSession, 57000);

        close(cashierSession, short10, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NOTE_REQUIRED"))
                .andExpect(jsonPath("$.message").value(containsString("short by KSh 10.00")));
        close(cashierSession, short10, "ok").andExpect(status().isBadRequest());            // too short to explain anything

        close(cashierSession, short10, "Gave wrong change to a customer").andExpect(status().isCreated())
                .andExpect(jsonPath("$.differenceMinor").value(-1000))
                .andExpect(jsonPath("$.note").value("Gave wrong change to a customer"));
    }

    @Test
    void anOverDrawerIsCalledOver() throws Exception {
        ordinaryDay();

        close(cashierSession, countId(cashierSession, 60000), null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("over by KSh 20.00")));
    }

    @Test
    void onlyTheLatestCountCanCloseTheDay() throws Exception {
        ordinaryDay();
        String first = countId(cashierSession, 50000);
        String second = countId(cashierSession, 58000);

        close(cashierSession, first, "First try").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COUNT_SUPERSEDED"));
        close(cashierSession, second, null).andExpect(status().isCreated());
    }

    @Test
    void anythingRecordedAfterTheCountMeansCountingAgain() throws Exception {
        ordinaryDay();
        String counted = countId(cashierSession, 58000);
        sale(cashierSession, line(soda, "1"), pay("CASH", 5000));

        close(cashierSession, counted, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COUNT_STALE"));

        String recount = countId(cashierSession, 63000);
        money(cashierSession, "TRANSPORT", "POCHI", 2000).andExpect(status().isCreated());   // not even cash
        close(cashierSession, recount, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COUNT_STALE"));

        close(cashierSession, countId(cashierSession, 63000), null).andExpect(status().isCreated());
    }

    @Test
    void aCountFromAnotherDayCannotCloseToday() throws Exception {
        ordinaryDay();
        String yesterdays = countId(ownerSession, 58000);
        close(ownerSession, yesterdays, null).andExpect(status().isCreated());

        nextDay();
        openDay(cashierSession, 58000).andExpect(status().isCreated());
        close(cashierSession, yesterdays, null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COUNT_NOT_FOUND"));
        close(cashierSession, UUID.randomUUID().toString(), null).andExpect(status().isNotFound());
    }

    @Test
    void aRetriedCloseClosesOnceAndGetsTheSameAnswer() throws Exception {
        ordinaryDay();
        String counted = countId(ownerSession, 58000);
        String key = UUID.randomUUID().toString();

        String id = read(closeWithKey(ownerSession, key, counted, null).andExpect(status().isCreated()), "$.id");
        closeWithKey(ownerSession, key, counted, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
        closeWithKey(ownerSession, key, counted, "Something else").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
        close(ownerSession, counted, null).andExpect(status().isConflict())                // a new close: nothing open
                .andExpect(jsonPath("$.code").value("NO_OPEN_DAY"));

        assertThat(jdbc.queryForObject("select count(*) from day_closes where shop_id = ?", Integer.class, shop.getId()))
                .isEqualTo(1);
    }

    @Test
    void aCashierCanCloseButOnlyTheOwnerSeesProfitAndCounts() throws Exception {
        ordinaryDay();
        countId(cashierSession, 50000);                                        // a first, wrong count

        close(cashierSession, countId(cashierSession, 58000), null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.snapshot.profit").doesNotExist())
                .andExpect(jsonPath("$.snapshot.counts").doesNotExist());

        doGet(cashierSession, shopUrl() + "/closes/" + DAY1)
                .andExpect(jsonPath("$.snapshot.profit").doesNotExist());
        doGet(ownerSession, shopUrl() + "/closes/" + DAY1)
                .andExpect(jsonPath("$.snapshot.profit.netSalesMinor").value(38000))
                .andExpect(jsonPath("$.snapshot.counts.length()").value(2));
    }

    @Test
    void nobodyOutsideTheShopCanCloseOrReadItsDays() throws Exception {
        ordinaryDay();
        String counted = countId(ownerSession, 58000);
        var outsiderSession = loginAs(OUTSIDER, PW);

        close(outsiderSession, counted, null).andExpect(status().isForbidden());
        close(ownerSession, counted, null).andExpect(status().isCreated());
        doGet(outsiderSession, shopUrl() + "/closes").andExpect(status().isForbidden());
        doGet(outsiderSession, shopUrl() + "/closes/" + DAY1).andExpect(status().isForbidden());
    }

    @Test
    void theIdempotencyKeyIsRequired() throws Exception {
        ordinaryDay();
        String counted = countId(ownerSession, 58000);

        doPostWithKey(ownerSession, currentDayUrl() + "/close", null, "{\"cashCountId\":\"%s\"}".formatted(counted))
                .andExpect(status().isBadRequest());
        doPostWithKey(ownerSession, currentDayUrl() + "/close", "not-a-uuid", "{\"cashCountId\":\"%s\"}".formatted(counted))
                .andExpect(status().isBadRequest());
    }
}

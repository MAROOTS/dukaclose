package com.dukaclose.api.closing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.support.AbstractDayApiTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Counting the drawer: what the server expects, who may see it, recounts and retries. */
class CashCountApiTest extends AbstractDayApiTest {

    private String countsUrl() {
        return currentDayUrl() + "/cash-counts";
    }

    @Test
    void theExpectedCashComesFromTheRecordsNotFromTheCounter() throws Exception {
        openDay(cashierSession, 100000).andExpect(status().isCreated());                    // KSh 1,000 float
        sale(cashierSession, line(sugar, "2"), pay("CASH", 38000));                          // + 380 cash
        sale(cashierSession, line(soda, "3"), pay("POCHI", 15000));                          // Pochi: not in the drawer
        money(cashierSession, "LUNCH", "CASH", 20000).andExpect(status().isCreated());       // - 200 cash

        count(cashierSession, 117000).andExpect(status().isCreated())
                .andExpect(jsonPath("$.countNumber").value(1))
                .andExpect(jsonPath("$.countedMinor").value(117000))
                .andExpect(jsonPath("$.expectedMinor").value(118000))
                .andExpect(jsonPath("$.differenceMinor").value(-1000))                       // KSh 10 short
                .andExpect(jsonPath("$.countedByName").value("Otieno"));
    }

    @Test
    void aCashierSeesTheExpectedFigureOnlyAfterCounting() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        sale(cashierSession, line(sugar, "1"), pay("CASH", 19000));

        // before counting, a cashier cannot see what the drawer "should" hold, so the count stays honest
        preview(cashierSession).andExpect(status().isOk()).andExpect(jsonPath("$.drawer").doesNotExist());
        preview(ownerSession).andExpect(jsonPath("$.drawer.expectedMinor").value(19000));

        count(cashierSession, 19000).andExpect(status().isCreated());
        preview(cashierSession).andExpect(jsonPath("$.drawer.expectedMinor").value(19000))
                .andExpect(jsonPath("$.drawer.countedMinor").value(19000))
                .andExpect(jsonPath("$.drawer.differenceMinor").value(0))
                .andExpect(jsonPath("$.drawer.countCurrent").value(true));

        // a sale after the count makes it out of date, and the figure is hidden again
        sale(cashierSession, line(soda, "1"), pay("CASH", 5000));
        preview(cashierSession).andExpect(jsonPath("$.drawer").doesNotExist());
        preview(ownerSession).andExpect(jsonPath("$.drawer.countCurrent").value(false))
                .andExpect(jsonPath("$.drawer.differenceMinor").doesNotExist());
    }

    @Test
    void everyCountIsKeptAndTheLatestIsTheOneThatCounts() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        sale(cashierSession, line(sugar, "1"), pay("CASH", 19000));

        count(cashierSession, 15000).andExpect(jsonPath("$.countNumber").value(1));
        count(ownerSession, 19000).andExpect(jsonPath("$.countNumber").value(2))
                .andExpect(jsonPath("$.differenceMinor").value(0));

        preview(ownerSession)
                .andExpect(jsonPath("$.counts.length()").value(2))
                .andExpect(jsonPath("$.counts[0].countedMinor").value(15000))
                .andExpect(jsonPath("$.counts[0].countedByName").value("Otieno"))
                .andExpect(jsonPath("$.counts[1].countedMinor").value(19000))
                .andExpect(jsonPath("$.counts[1].countedByName").value("Akinyi"))
                .andExpect(jsonPath("$.drawer.countNumber").value(2))
                .andExpect(jsonPath("$.drawer.countedMinor").value(19000));
    }

    @Test
    void aRetriedCountIsSavedOnce() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        String key = UUID.randomUUID().toString();

        String first = read(doPostWithKey(cashierSession, countsUrl(), key, "{\"countedMinor\":5000}")
                .andExpect(status().isCreated()), "$.id");
        doPostWithKey(cashierSession, countsUrl(), key, "{\"countedMinor\":5000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(first));
        doPostWithKey(cashierSession, countsUrl(), key, "{\"countedMinor\":6000}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));

        assertThat(jdbc.queryForObject("select count(*) from cash_counts where shop_id = ?", Integer.class, shop.getId()))
                .isEqualTo(1);
    }

    @Test
    void countingNeedsAnOpenDayAndASensibleAmount() throws Exception {
        count(cashierSession, 0).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_OPEN_DAY"));

        openDay(cashierSession, 0).andExpect(status().isCreated());
        count(cashierSession, -100).andExpect(status().isBadRequest());
        doPostWithKey(cashierSession, countsUrl(), UUID.randomUUID().toString(), "{}").andExpect(status().isBadRequest());
        count(cashierSession, 0).andExpect(status().isCreated())                             // an empty drawer is a count
                .andExpect(jsonPath("$.differenceMinor").value(0));
    }

    @Test
    void nobodyOutsideTheShopCanCountOrSeeTheDrawer() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        var outsiderSession = loginAs(OUTSIDER, PW);

        count(outsiderSession, 1000).andExpect(status().isForbidden());
        preview(outsiderSession).andExpect(status().isForbidden());
        count(null, 1000).andExpect(status().isUnauthorized());
    }
}

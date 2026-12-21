package com.dukaclose.api.day;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.support.AbstractDayApiTest;
import org.junit.jupiter.api.Test;

/** From one day to the next: tonight's counted cash is tomorrow's float, and days follow each other in order. */
class CarryOverApiTest extends AbstractDayApiTest {

    /** Day one: float KSh 200, one cash sale of KSh 380, closed on a count of KSh 580. */
    private void dayOneClosedOn(long countedMinor, String note) throws Exception {
        openDay(cashierSession, 20000).andExpect(status().isCreated());
        sale(cashierSession, line(sugar, "2"), pay("CASH", 38000));
        close(cashierSession, countId(cashierSession, countedMinor), note).andExpect(status().isCreated());
    }

    @Test
    void theVeryFirstDayHasNothingToCarryOver() throws Exception {
        doGet(ownerSession, currentDayUrl()).andExpect(status().isOk())
                .andExpect(jsonPath("$.today").value(DAY1.toString()))
                .andExpect(jsonPath("$.openDay").doesNotExist())
                .andExpect(jsonPath("$.suggestedFloatMinor").doesNotExist())
                .andExpect(jsonPath("$.lastCloseDate").doesNotExist());

        openDay(ownerSession, 30000).andExpect(status().isCreated())
                .andExpect(jsonPath("$.businessDate").value(DAY1.toString()))
                .andExpect(jsonPath("$.openingFloatMinor").value(30000))
                .andExpect(jsonPath("$.carriedOverMinor").doesNotExist())
                .andExpect(jsonPath("$.floatDifferenceMinor").doesNotExist());
    }

    @Test
    void tonightsCountIsTomorrowsSuggestedFloat() throws Exception {
        dayOneClosedOn(58000, null);
        nextDay();

        doGet(cashierSession, currentDayUrl())
                .andExpect(jsonPath("$.today").value(DAY1.plusDays(1).toString()))
                .andExpect(jsonPath("$.suggestedFloatMinor").value(58000))
                .andExpect(jsonPath("$.lastCloseDate").value(DAY1.toString()));

        openDay(ownerSession, 58000).andExpect(status().isCreated())
                .andExpect(jsonPath("$.carriedOverMinor").value(58000))
                .andExpect(jsonPath("$.floatDifferenceMinor").value(0));
    }

    @Test
    void whatCarriesOverIsWhatWasCountedNotWhatWasExpected() throws Exception {
        dayOneClosedOn(57000, "KSh 10 missing, will ask Otieno");
        nextDay();

        doGet(cashierSession, currentDayUrl()).andExpect(jsonPath("$.suggestedFloatMinor").value(57000));
    }

    @Test
    void aDifferentOpeningFloatIsShownToTheOwnerOnly() throws Exception {
        dayOneClosedOn(58000, null);
        nextDay();

        openDay(cashierSession, 50000).andExpect(status().isCreated())
                .andExpect(jsonPath("$.openingFloatMinor").value(50000))
                .andExpect(jsonPath("$.carriedOverMinor").doesNotExist())
                .andExpect(jsonPath("$.floatDifferenceMinor").doesNotExist());

        doGet(ownerSession, currentDayUrl())
                .andExpect(jsonPath("$.openDay.carriedOverMinor").value(58000))
                .andExpect(jsonPath("$.openDay.floatDifferenceMinor").value(-8000));
        preview(ownerSession).andExpect(jsonPath("$.drawer.floatDifferenceMinor").value(-8000))
                .andExpect(jsonPath("$.drawer.expectedMinor").value(50000));         // the drawer starts from what is really there
    }

    @Test
    void aShopClosedForAFewDaysStillCarriesItsLastCount() throws Exception {
        dayOneClosedOn(58000, null);
        nextDay();
        nextDay();
        nextDay();

        doGet(cashierSession, currentDayUrl()).andExpect(jsonPath("$.suggestedFloatMinor").value(58000))
                .andExpect(jsonPath("$.lastCloseDate").value(DAY1.toString()));
        openDay(cashierSession, 58000).andExpect(status().isCreated())
                .andExpect(jsonPath("$.businessDate").value(DAY1.plusDays(3).toString()));
    }

    @Test
    void yesterdayMustBeClosedBeforeTodayCanOpen() throws Exception {
        openDay(cashierSession, 20000).andExpect(status().isCreated());
        sale(cashierSession, line(sugar, "1"), pay("CASH", 19000));
        nextDay();

        doGet(cashierSession, currentDayUrl())
                .andExpect(jsonPath("$.openDay.businessDate").value(DAY1.toString()))
                .andExpect(jsonPath("$.openDay.stale").value(true));
        openDay(cashierSession, 0).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PREVIOUS_DAY_OPEN"));

        // yesterday's book is closed the next morning, under yesterday's date
        close(cashierSession, countId(cashierSession, 39000), null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.businessDate").value(DAY1.toString()));
        openDay(cashierSession, 39000).andExpect(status().isCreated())
                .andExpect(jsonPath("$.businessDate").value(DAY1.plusDays(1).toString()));
    }

    @Test
    void aDayOpensOnceAndClosesOnce() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        openDay(ownerSession, 0).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DAY_ALREADY_OPEN"));

        closeTheDay();
        openDay(cashierSession, 0).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DAY_ALREADY_CLOSED"));
    }

    @Test
    void theFloatMustBeAPositiveAmount() throws Exception {
        openDay(cashierSession, -1).andExpect(status().isBadRequest());
        doPost(cashierSession, shopUrl() + "/days", "{}").andExpect(status().isBadRequest());
        openDay(loginAs(OUTSIDER, PW), 0).andExpect(status().isForbidden());
    }
}

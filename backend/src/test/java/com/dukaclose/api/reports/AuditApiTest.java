package com.dukaclose.api.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.day.BusinessClock;
import com.dukaclose.api.support.AbstractReportsApiTest;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

/**
 * The owner's history: one list over every record the shops keep, with who did it and how much. Nothing is copied
 * into it, so it can never disagree with the records themselves.
 *
 * Events are stamped with the real time they were saved, so these tests trade on the real calendar day.
 */
class AuditApiTest extends AbstractReportsApiTest {

    private String reversedSale;

    @BeforeEach
    void onTheRealCalendar() {
        today = LocalDate.now(BusinessClock.ZONE);
    }

    /**
     * Besides the setup's two stock receipts and two first prices: a day opened with KSh 10, a soda sale reversed,
     * sugar sold on deni to Mama Rose, KSh 40 repaid, lunch paid, KSh 20 received and reversed, a soda damaged,
     * and the day closed on the KSh 20 expected. Fifteen events in all.
     */
    private void aDayOfTrading() throws Exception {
        openDay(cashierSession, 1000).andExpect(status().isCreated());
        reversedSale = sale(cashierSession, line(soda, "2"), pay("CASH", 10000));
        reverseSale(ownerSession, reversedSale).andExpect(status().isOk());
        roseId = JsonPath.read(deniSale(cashierSession, line(sugar, "1"), "Mama Rose", "0711000111",
                pay("DENI", 19000)), "$.deni.customerId");
        repay(cashierSession, roseId, "CASH", 4000).andExpect(status().isCreated());
        money(cashierSession, "LUNCH", "CASH", 3000).andExpect(status().isCreated());
        reverseMoney(read(money(cashierSession, "OTHER_CASH_RECEIVED", "CASH", 2000)
                .andExpect(status().isCreated()), "$.id")).andExpect(status().isOk());
        adjust(soda, "-1", "DAMAGED").andExpect(status().isCreated());
        closeTheDay();
    }

    private String events(String query) {
        return "/audit-events" + (query.isEmpty() ? "" : "?" + query);
    }

    // ---------- what is in it ----------

    @Test
    void everyRecordShowsUpOnceInItsCategory() throws Exception {
        aDayOfTrading();

        report(ownerSession, events("")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(15));
        Map<String, Integer> expected = Map.of("SALES", 3, "DENI", 1, "MONEY", 3, "STOCK", 3, "CLOSE", 3,
                "SETUP", 2, "ACCESS", 0);
        for (var e : expected.entrySet()) {
            report(ownerSession, events("category=" + e.getKey())).andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(e.getValue()));
        }
        // a sale's own stock movement is a consequence, not an event: only receipts and the adjustment
        List<String> stock = JsonPath.read(report(ownerSession, events("category=STOCK")).andReturn().getResponse()
                .getContentAsString(), "$.items[*].kind");
        assertThat(stock).containsExactlyInAnyOrder("STOCK_RECEIVED", "STOCK_RECEIVED", "STOCK_ADJUSTED");
    }

    @Test
    void eachEventSaysWhoWhatAndHowMuch() throws Exception {
        aDayOfTrading();

        report(ownerSession, events("kind=SALE_REVERSED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].category").value("SALES"))
                .andExpect(jsonPath("$.items[0].entityType").value("SALE"))
                .andExpect(jsonPath("$.items[0].entityId").value(reversedSale))
                .andExpect(jsonPath("$.items[0].receiptNo").value(1))
                .andExpect(jsonPath("$.items[0].amountMinor").value(10000))
                .andExpect(jsonPath("$.items[0].reason").value("Rang up by mistake"))
                .andExpect(jsonPath("$.items[0].actorName").value("Akinyi"))
                .andExpect(jsonPath("$.items[0].shopName").value("Kikuyu"))
                .andExpect(jsonPath("$.items[0].occurredAt").exists());

        report(ownerSession, events("kind=DEBT_PAYMENT_RECORDED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].entityType").value("DEBT_PAYMENT"))
                .andExpect(jsonPath("$.items[0].amountMinor").value(4000))
                .andExpect(jsonPath("$.items[0].details.method").value("CASH"))
                .andExpect(jsonPath("$.items[0].actorName").value("Otieno"));

        report(ownerSession, events("kind=MONEY_OUT_RECORDED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].amountMinor").value(3000))
                .andExpect(jsonPath("$.items[0].reason").value("Test entry"))
                .andExpect(jsonPath("$.items[0].details.category").value("LUNCH"))
                .andExpect(jsonPath("$.items[0].details.method").value("CASH"));
        report(ownerSession, events("kind=MONEY_REVERSED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].amountMinor").value(2000))
                .andExpect(jsonPath("$.items[0].reason").value("Entered twice"))
                .andExpect(jsonPath("$.items[0].details.category").value("OTHER_CASH_RECEIVED"));

        report(ownerSession, events("kind=STOCK_ADJUSTED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].details.item").value("Soda"))
                .andExpect(jsonPath("$.items[0].details.quantity").value(-1))
                .andExpect(jsonPath("$.items[0].details.reason").value("DAMAGED"))
                .andExpect(jsonPath("$.items[0].reason").value("Shelf check"));

        report(ownerSession, events("kind=DAY_OPENED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].amountMinor").value(1000))
                .andExpect(jsonPath("$.items[0].actorName").value("Otieno"))
                .andExpect(jsonPath("$.items[0].details.businessDate").value(today.toString()));
        report(ownerSession, events("kind=CASH_COUNTED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].amountMinor").value(2000))
                .andExpect(jsonPath("$.items[0].details.expectedMinor").value(2000));
        report(ownerSession, events("kind=DAY_CLOSED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].amountMinor").value(19000))               // the day's sales
                .andExpect(jsonPath("$.items[0].actorName").value("Akinyi"))
                .andExpect(jsonPath("$.items[0].details.countedMinor").value(2000))
                .andExpect(jsonPath("$.items[0].details.differenceMinor").value(0))
                .andExpect(jsonPath("$.items[0].details.businessDate").value(today.toString()));
    }

    // ---------- filters ----------

    @Test
    void theHistoryCanBeNarrowedByKindPersonAndShop() throws Exception {
        aDayOfTrading();

        report(ownerSession, events("kind=sale_recorded,SALE_REVERSED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));
        report(ownerSession, events("category=MONEY&kind=SALE_RECORDED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.items.length()").value(0));

        // everything the cashier did, and nothing else
        String mine = report(ownerSession, events("actorId=" + cashier.getId())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat((List<String>) JsonPath.read(mine, "$.items[*].kind")).containsExactlyInAnyOrder(
                "DAY_OPENED", "SALE_RECORDED", "SALE_RECORDED", "DEBT_PAYMENT_RECORDED", "MONEY_OUT_RECORDED",
                "MONEY_IN_RECORDED");
        assertThat((List<String>) JsonPath.read(mine, "$.items[*].actorName")).containsOnly("Otieno");

        // a business-wide change has no shop, so picking the shop leaves it out
        doPut(ownerSession, businessUrl() + "/customers/" + roseId + "/credit-limit", "{\"creditLimitMinor\":50000}")
                .andExpect(status().isOk());
        report(ownerSession, events("")).andExpect(jsonPath("$.totalElements").value(16));
        report(ownerSession, events("shopId=" + shop.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(15));

        report(ownerSession, events("kind=REFUND")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_KIND"));
        report(ownerSession, events("category=PROFIT")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CATEGORY"));
    }

    @Test
    void theHistoryDefaultsToTheLastSevenDays() throws Exception {
        aDayOfTrading();

        report(ownerSession, events("")).andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value(today.minusDays(6).toString()))
                .andExpect(jsonPath("$.to").value(today.toString()));
        LocalDate yesterday = today.minusDays(1);
        report(ownerSession, events("from=" + yesterday + "&to=" + yesterday)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        report(ownerSession, events("from=" + today + "&to=" + today)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(15));

        report(ownerSession, events("to=" + today.plusDays(1))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DATE"));
        report(ownerSession, events("from=" + today + "&to=" + yesterday)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RANGE"));
        report(ownerSession, events("from=" + today.minusDays(400) + "&to=" + today)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RANGE_TOO_LARGE"));
    }

    @Test
    void theHistoryComesInPages() throws Exception {
        aDayOfTrading();

        report(ownerSession, events("size=4")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(4))
                .andExpect(jsonPath("$.totalPages").value(4));
        report(ownerSession, events("size=4&page=3")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3));
        report(ownerSession, events("size=500")).andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));
    }

    // ---------- whose history ----------

    @Test
    void eachBusinessSeesOnlyItsOwnHistory() throws Exception {
        aDayOfTrading();
        MockHttpSession neighbour = loginAs(OUTSIDER, PW);
        doPost(neighbour, "/api/v1/shops/" + outsiderShop.getId() + "/days", "{\"openingFloatMinor\":500}")
                .andExpect(status().isCreated());

        report(ownerSession, events("kind=DAY_OPENED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].shopName").value("Kikuyu"));
        report(ownerSession, events("actorId=" + outsider.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        report(ownerSession, events("shopId=" + outsiderShop.getId())).andExpect(status().isForbidden());

        doGet(neighbour, "/api/v1/businesses/" + outsiderBusiness.getId() + "/audit-events").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].kind").value("DAY_OPENED"))
                .andExpect(jsonPath("$.items[0].shopName").value("Jirani Main"));
    }

    @Test
    void onlyTheBusinessOwnerReadsTheHistory() throws Exception {
        report(cashierSession, events("")).andExpect(status().isForbidden());
        report(null, events("")).andExpect(status().isUnauthorized());
        report(loginAs(OUTSIDER, PW), events("")).andExpect(status().isForbidden());
    }
}

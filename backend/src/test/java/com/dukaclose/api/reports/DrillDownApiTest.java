package com.dukaclose.api.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.support.AbstractReportsApiTest;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * The lists behind the dashboard's numbers. Each list's summary must be the dashboard figure it explains,
 * over the same days, or the owner who taps a number sees a list that does not add up to it.
 */
class DrillDownApiTest extends AbstractReportsApiTest {

    private static final String BOTH_DAYS = "from=" + DAY1 + "&to=" + DAY2;

    private static DocumentContext json(ResultActions result) throws Exception {
        return JsonPath.parse(result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private static long number(DocumentContext json, String path) {
        return ((Number) json.read(path)).longValue();
    }

    // ---------- every list adds up to its dashboard figure ----------

    @Test
    void eachListAddsUpToTheDashboardFigureItExplains() throws Exception {
        twoBusyDays();
        DocumentContext week = json(dashboard(ownerSession, "period=week"));         // Sunday to Tuesday: both days

        record Pair(String list, String figure, long expected, long rows) {}
        for (Pair p : List.of(
                new Pair("/sales?" + BOTH_DAYS, "salesTotalMinor", 82000, 5),            // the reversed sale is listed, not added
                new Pair("/money-movements?expensesOnly=true&" + BOTH_DAYS, "operatingExpensesMinor", 3000, 2),
                new Pair("/debt-payments?" + BOTH_DAYS, "collectionsTotalMinor", 5000, 2),
                new Pair("/refunds?" + BOTH_DAYS, "refundsTotalMinor", 19000, 1),
                new Pair("/write-offs?" + BOTH_DAYS, "writeOffsMinor", 10000, 1),
                new Pair("/stock-adjustments?" + BOTH_DAYS, "shrinkageMinor", 2000, 2))) { // found stock is listed, not shrinkage
            DocumentContext page = json(report(ownerSession, p.list()));
            assertThat(number(page, "$.summaryMinor")).as(p.list()).isEqualTo(number(week, "$.totals." + p.figure()));
            assertThat(number(page, "$.summaryMinor")).as(p.list()).isEqualTo(p.expected());
            assertThat(number(page, "$.totalElements")).as(p.list() + " rows").isEqualTo(p.rows());
        }

        // and day by day, against each close
        for (var day : List.of(DAY1, DAY2)) {
            DocumentContext close = json(doGet(ownerSession, shopUrl() + "/closes/" + day));
            String range = "from=" + day + "&to=" + day;
            assertThat(number(json(report(ownerSession, "/sales?" + range)), "$.summaryMinor"))
                    .isEqualTo(number(close, "$.snapshot.sales.totalMinor"));
            assertThat(number(json(report(ownerSession, "/debt-payments?" + range)), "$.summaryMinor"))
                    .isEqualTo(number(close, "$.snapshot.collections.totalMinor"));
            assertThat(number(json(report(ownerSession, "/stock-adjustments?" + range)), "$.summaryMinor"))
                    .isEqualTo(number(close, "$.snapshot.profit.shrinkageMinor"));
            assertThat(number(json(report(ownerSession, "/write-offs?" + range)), "$.summaryMinor"))
                    .isEqualTo(number(close, "$.snapshot.profit.writeOffsMinor"));
        }
    }

    // ---------- the rows ----------

    @Test
    void salesShowHowEachWasPaidAndCanBeFilteredByStatus() throws Exception {
        twoBusyDays();

        report(ownerSession, "/sales?" + BOTH_DAYS).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].businessDate").value(DAY2.toString()))     // newest day first
                .andExpect(jsonPath("$.items[0].receiptNo").value(5))
                .andExpect(jsonPath("$.items[0].status").value("REVERSED"))
                .andExpect(jsonPath("$.items[0].cashierName").value("Otieno"))
                .andExpect(jsonPath("$.items[0].shopName").value("Kikuyu"))
                .andExpect(jsonPath("$.items[3].receiptNo").value(2))
                .andExpect(jsonPath("$.items[3].payments[0].method").value("DENI"))
                .andExpect(jsonPath("$.items[3].payments[0].amountMinor").value(15000));

        report(ownerSession, "/sales?status=reversed&" + BOTH_DAYS).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.summaryMinor").value(0));
        report(ownerSession, "/sales?status=COMPLETED&" + BOTH_DAYS).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.summaryMinor").value(82000));
        report(ownerSession, "/sales?status=VOID").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS"));
    }

    @Test
    void moneyShowsReversedEntriesAndWhichAreExpenses() throws Exception {
        twoBusyDays();

        report(ownerSession, "/money-movements").andExpect(status().isOk())          // today: day two
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.summaryMinor").value(23000))                     // lunch + stock purchase; transport reversed
                .andExpect(jsonPath("$.items[0].category").value("STOCK_PURCHASE"))     // newest first
                .andExpect(jsonPath("$.items[0].method").value("POCHI"))
                .andExpect(jsonPath("$.items[0].operatingExpense").value(false))
                .andExpect(jsonPath("$.items[1].category").value("TRANSPORT"))
                .andExpect(jsonPath("$.items[1].reversed").value(true))
                .andExpect(jsonPath("$.items[2].category").value("LUNCH"))
                .andExpect(jsonPath("$.items[2].operatingExpense").value(true))
                .andExpect(jsonPath("$.items[2].createdByName").value("Otieno"))
                .andExpect(jsonPath("$.items[2].note").value("Test entry"));

        report(ownerSession, "/money-movements?category=lunch").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.summaryMinor").value(3000));
        report(ownerSession, "/money-movements?category=RENT").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CATEGORY"));
    }

    @Test
    void repaymentsRefundsAndWriteOffsSayWhoAndWhatTheyWereFor() throws Exception {
        twoBusyDays();

        report(ownerSession, "/debt-payments").andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[?(@.reversed == true)].method").value("POCHI"))
                .andExpect(jsonPath("$.items[?(@.reversed == false)].amountMinor").value(5000))
                .andExpect(jsonPath("$.items[0].customerName").value("Mama Rose"))
                .andExpect(jsonPath("$.items[0].receivedByName").value("Otieno"));

        report(ownerSession, "/refunds").andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].businessDate").value(DAY2.toString()))     // dated by the refund's day
                .andExpect(jsonPath("$.items[0].saleDate").value(DAY1.toString()))
                .andExpect(jsonPath("$.items[0].saleReceiptNo").value(1))
                .andExpect(jsonPath("$.items[0].totalMinor").value(19000))
                .andExpect(jsonPath("$.items[0].debtCreditMinor").value(0))
                .andExpect(jsonPath("$.items[0].reason").value("Customer brought it back"))
                .andExpect(jsonPath("$.items[0].refundedByName").value("Akinyi"));
        report(ownerSession, "/refunds?from=" + DAY1 + "&to=" + DAY1).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));                        // never on the sale's day

        report(ownerSession, "/write-offs").andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].customerName").value("Mama Rose"))
                .andExpect(jsonPath("$.items[0].saleReceiptNo").value(2))
                .andExpect(jsonPath("$.items[0].amountMinor").value(10000))
                .andExpect(jsonPath("$.items[0].reason").value("Moved away, cannot pay"))
                .andExpect(jsonPath("$.items[0].writtenOffByName").value("Akinyi"));
    }

    @Test
    void adjustmentsShowTheirCostAndOnlyLossesAreShrinkage() throws Exception {
        twoBusyDays();

        report(ownerSession, "/stock-adjustments").andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].itemName").value("Sugar"))               // newest first
                .andExpect(jsonPath("$.items[0].reason").value("FOUND"))
                .andExpect(jsonPath("$.items[0].quantityDelta").value(0.5))
                .andExpect(jsonPath("$.items[0].valueMinor").value(6000))
                .andExpect(jsonPath("$.items[0].shrinkage").value(false))
                .andExpect(jsonPath("$.items[1].itemName").value("Soda"))
                .andExpect(jsonPath("$.items[1].reason").value("DAMAGED"))
                .andExpect(jsonPath("$.items[1].valueMinor").value(2000))
                .andExpect(jsonPath("$.items[1].shrinkage").value(true))
                .andExpect(jsonPath("$.items[1].byName").value("Akinyi"))
                .andExpect(jsonPath("$.summaryMinor").value(2000));

        report(ownerSession, "/stock-adjustments?reason=found").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.summaryMinor").value(0));
        report(ownerSession, "/stock-adjustments?reason=STOLEN").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REASON"));
    }

    // ---------- dates and pages ----------

    @Test
    void theDatesDefaultToTodayAndMustMakeSense() throws Exception {
        twoBusyDays();

        report(ownerSession, "/sales").andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value(DAY2.toString()))
                .andExpect(jsonPath("$.to").value(DAY2.toString()))
                .andExpect(jsonPath("$.totalElements").value(3));
        report(ownerSession, "/sales?from=" + DAY1 + "&to=" + DAY1).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.summaryMinor").value(53000));

        report(ownerSession, "/sales?from=" + DAY2 + "&to=" + DAY1).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RANGE"));
        report(ownerSession, "/sales?to=" + DAY2.plusDays(1)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DATE"));
        report(ownerSession, "/sales?from=" + DAY2.minusDays(366) + "&to=" + DAY2).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RANGE_TOO_LARGE"));
        report(ownerSession, "/sales?from=" + DAY2.minusDays(365) + "&to=" + DAY2).andExpect(status().isOk());
    }

    @Test
    void longListsComeInPagesOfAtMostFifty() throws Exception {
        twoBusyDays();

        report(ownerSession, "/sales?size=2&page=1&" + BOTH_DAYS).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.summaryMinor").value(82000));                    // the summary is for every page
        report(ownerSession, "/sales?size=500&page=-3&" + BOTH_DAYS).andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.items.length()").value(5));
    }

    // ---------- who may look ----------

    @Test
    void onlyTheBusinessOwnerSeesTheLists() throws Exception {
        twoBusyDays();

        for (String list : List.of("/sales", "/money-movements", "/debt-payments", "/refunds", "/write-offs",
                "/stock-adjustments")) {
            report(cashierSession, list).andExpect(status().isForbidden());
            report(null, list).andExpect(status().isUnauthorized());
            report(loginAs(OUTSIDER, PW), list).andExpect(status().isForbidden());
            report(ownerSession, list + "?shopId=" + outsiderShop.getId()).andExpect(status().isForbidden());
            report(ownerSession, list + "?shopId=" + shop.getId()).andExpect(status().isOk());
        }
    }
}

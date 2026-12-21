package com.dukaclose.api.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.business.Shop;
import com.dukaclose.api.support.AbstractReportsApiTest;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * The owner's dashboard: today, this week and this month, for one shop or all of them. Every daily figure must
 * be the figure that day's close froze, to the cent, or the owner sees two different truths.
 */
class DashboardApiTest extends AbstractReportsApiTest {

    /** Each dashboard total, and where the close keeps the same figure. */
    private static final Map<String, String> SAME_FIGURE = new LinkedHashMap<>();
    static {
        SAME_FIGURE.put("salesCount", "$.snapshot.sales.count");
        SAME_FIGURE.put("salesTotalMinor", "$.snapshot.sales.totalMinor");
        SAME_FIGURE.put("cashSalesMinor", "$.snapshot.sales.cashMinor");
        SAME_FIGURE.put("pochiSalesMinor", "$.snapshot.sales.pochiMinor");
        SAME_FIGURE.put("tillSalesMinor", "$.snapshot.sales.tillMinor");
        SAME_FIGURE.put("deniSalesMinor", "$.snapshot.sales.deniMinor");
        SAME_FIGURE.put("refundsCount", "$.snapshot.refunds.count");
        SAME_FIGURE.put("refundsTotalMinor", "$.snapshot.refunds.totalMinor");
        SAME_FIGURE.put("netSalesMinor", "$.snapshot.profit.netSalesMinor");
        SAME_FIGURE.put("collectionsTotalMinor", "$.snapshot.collections.totalMinor");
        SAME_FIGURE.put("cashCollectionsMinor", "$.snapshot.collections.cashMinor");
        SAME_FIGURE.put("pochiCollectionsMinor", "$.snapshot.collections.pochiMinor");
        SAME_FIGURE.put("tillCollectionsMinor", "$.snapshot.collections.tillMinor");
        SAME_FIGURE.put("operatingExpensesMinor", "$.snapshot.profit.operatingExpensesMinor");
        SAME_FIGURE.put("costOfGoodsSoldMinor", "$.snapshot.profit.costOfGoodsSoldMinor");
        SAME_FIGURE.put("grossProfitMinor", "$.snapshot.profit.grossProfitMinor");
        SAME_FIGURE.put("estimatedProfitMinor", "$.snapshot.profit.estimatedProfitMinor");
        SAME_FIGURE.put("writeOffsMinor", "$.snapshot.profit.writeOffsMinor");
        SAME_FIGURE.put("shrinkageMinor", "$.snapshot.profit.shrinkageMinor");
    }

    private static DocumentContext json(ResultActions result) throws Exception {
        return JsonPath.parse(result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private static long number(DocumentContext json, String path) {
        return ((Number) json.read(path)).longValue();
    }

    // ---------- the figures ----------

    @Test
    void todayShowsTheDaysFiguresWithYesterdayAlongside() throws Exception {
        twoBusyDays();

        dashboard(ownerSession, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("today"))
                .andExpect(jsonPath("$.asOf").value(DAY2.toString()))
                .andExpect(jsonPath("$.from").value(DAY2.toString()))
                .andExpect(jsonPath("$.to").value(DAY2.toString()))
                .andExpect(jsonPath("$.previousFrom").value(DAY1.toString()))
                .andExpect(jsonPath("$.previousTo").value(DAY1.toString()))
                // the reversed cash sale is gone; the refund is not a negative sale
                .andExpect(jsonPath("$.totals.salesCount").value(2))
                .andExpect(jsonPath("$.totals.salesTotalMinor").value(29000))
                .andExpect(jsonPath("$.totals.cashSalesMinor").value(0))
                .andExpect(jsonPath("$.totals.pochiSalesMinor").value(19000))
                .andExpect(jsonPath("$.totals.tillSalesMinor").value(10000))
                .andExpect(jsonPath("$.totals.deniSalesMinor").value(0))
                .andExpect(jsonPath("$.totals.refundsCount").value(1))
                .andExpect(jsonPath("$.totals.refundsTotalMinor").value(19000))
                .andExpect(jsonPath("$.totals.netSalesMinor").value(10000))
                // the reversed Pochi repayment is gone
                .andExpect(jsonPath("$.totals.collectionsTotalMinor").value(5000))
                .andExpect(jsonPath("$.totals.cashCollectionsMinor").value(5000))
                .andExpect(jsonPath("$.totals.pochiCollectionsMinor").value(0))
                // lunch only: transport was reversed, and buying stock is not an expense
                .andExpect(jsonPath("$.totals.operatingExpensesMinor").value(3000))
                // 1 kg sugar (120) + 2 sodas (40) sold, less the 1 kg (120) back on the shelf
                .andExpect(jsonPath("$.totals.costOfGoodsSoldMinor").value(4000))
                .andExpect(jsonPath("$.totals.grossProfitMinor").value(6000))
                .andExpect(jsonPath("$.totals.estimatedProfitMinor").value(3000))
                .andExpect(jsonPath("$.totals.writeOffsMinor").value(10000))
                .andExpect(jsonPath("$.totals.shrinkageMinor").value(2000))          // the damaged soda; found sugar is not shrinkage
                // yesterday, for comparison
                .andExpect(jsonPath("$.previous.salesCount").value(2))
                .andExpect(jsonPath("$.previous.salesTotalMinor").value(53000))
                .andExpect(jsonPath("$.previous.cashSalesMinor").value(38000))
                .andExpect(jsonPath("$.previous.deniSalesMinor").value(15000))
                .andExpect(jsonPath("$.previous.costOfGoodsSoldMinor").value(30000))
                .andExpect(jsonPath("$.previous.grossProfitMinor").value(23000))
                .andExpect(jsonPath("$.previous.refundsTotalMinor").value(0))
                // Mama Rose repaid 50 and the rest was written off: nobody owes anything
                .andExpect(jsonPath("$.deni.outstandingMinor").value(0))
                .andExpect(jsonPath("$.deni.customerCount").value(0))
                .andExpect(jsonPath("$.byDay.length()").value(1))
                .andExpect(jsonPath("$.byShop.length()").value(1))
                .andExpect(jsonPath("$.byShop[0].name").value("Kikuyu"))
                .andExpect(jsonPath("$.byShop[0].totals.salesTotalMinor").value(29000));
    }

    @Test
    void everyDailyFigureIsTheFigureThatDaysCloseFroze() throws Exception {
        twoBusyDays();

        for (LocalDate day : new LocalDate[]{DAY1, DAY2}) {
            DocumentContext dash = json(dashboard(ownerSession, "period=today&asOf=" + day));
            DocumentContext close = json(doGet(ownerSession, shopUrl() + "/closes/" + day));
            SAME_FIGURE.forEach((figure, closePath) -> assertThat(number(dash, "$.totals." + figure))
                    .as(figure + " on " + day).isEqualTo(number(close, closePath)));
            // and the one figure the close keeps on its own row
            assertThat(number(dash, "$.totals.salesTotalMinor")).isEqualTo(number(close, "$.salesTotalMinor"));
        }
    }

    @Test
    void theWeekRunsFromSundayAndAddsUpItsDays() throws Exception {
        twoBusyDays();

        DocumentContext week = json(dashboard(ownerSession, "period=week"));
        assertThat((String) week.read("$.from")).isEqualTo("2026-11-01");                 // Sunday
        assertThat((String) week.read("$.to")).isEqualTo(DAY2.toString());
        assertThat((String) week.read("$.previousFrom")).isEqualTo("2026-10-25");
        assertThat((String) week.read("$.previousTo")).isEqualTo("2026-10-27");          // the same three days, a week earlier
        assertThat((Integer) week.read("$.byDay.length()")).isEqualTo(3);
        assertThat((String) week.read("$.byDay[0].date")).isEqualTo("2026-11-01");
        assertThat(number(week, "$.byDay[0].totals.salesCount")).isZero();             // a day with no trading is still a row

        DocumentContext monday = json(dashboard(ownerSession, "asOf=" + DAY1));
        DocumentContext tuesday = json(dashboard(ownerSession, "asOf=" + DAY2));
        for (String figure : SAME_FIGURE.keySet()) {
            long both = number(monday, "$.totals." + figure) + number(tuesday, "$.totals." + figure);
            assertThat(number(week, "$.totals." + figure)).as("week " + figure).isEqualTo(both);
            assertThat(number(week, "$.byDay[1].totals." + figure)).as("Monday " + figure)
                    .isEqualTo(number(monday, "$.totals." + figure));
            assertThat(number(week, "$.byDay[2].totals." + figure)).as("Tuesday " + figure)
                    .isEqualTo(number(tuesday, "$.totals." + figure));
        }
        assertThat(number(week, "$.totals.salesTotalMinor")).isEqualTo(82000);
        assertThat(number(week, "$.totals.netSalesMinor")).isEqualTo(63000);
        assertThat(number(week, "$.previous.salesTotalMinor")).isZero();

        // the month so far holds the same two days
        dashboard(ownerSession, "period=month").andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-11-01"))
                .andExpect(jsonPath("$.previousFrom").value("2026-10-01"))
                .andExpect(jsonPath("$.previousTo").value("2026-10-03"))
                .andExpect(jsonPath("$.totals.salesTotalMinor").value(82000));
    }

    @Test
    void aLaterWeekIsComparedWithTheSameDaysOfTheWeekBefore() throws Exception {
        twoBusyDays();

        today = DAY1.plusDays(7);                                   // the next Monday
        openDay(cashierSession, 41000).andExpect(status().isCreated());
        sale(cashierSession, line(soda, "1"), pay("CASH", 5000));

        // Sunday and Monday this week, against Sunday and Monday last week: Tuesday's trading is not in it yet
        dashboard(ownerSession, "period=week").andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-11-08"))
                .andExpect(jsonPath("$.previousFrom").value("2026-11-01"))
                .andExpect(jsonPath("$.previousTo").value("2026-11-02"))
                .andExpect(jsonPath("$.totals.salesTotalMinor").value(5000))
                .andExpect(jsonPath("$.previous.salesTotalMinor").value(53000));
    }

    @Test
    void theMonthComparesWithTheSameDaysOfALastMonthThatMayBeShorter() throws Exception {
        today = LocalDate.of(2027, 4, 1);

        dashboard(ownerSession, "period=month&asOf=2027-03-31").andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2027-03-01"))
                .andExpect(jsonPath("$.to").value("2027-03-31"))
                .andExpect(jsonPath("$.previousFrom").value("2027-02-01"))
                .andExpect(jsonPath("$.previousTo").value("2027-02-28"))          // February has no 31st
                .andExpect(jsonPath("$.byDay.length()").value(31))
                .andExpect(jsonPath("$.totals.salesCount").value(0));

        dashboard(ownerSession, "period=WEEK&asOf=2027-03-31").andExpect(status().isOk())  // any case will do
                .andExpect(jsonPath("$.period").value("week"))
                .andExpect(jsonPath("$.from").value("2027-03-28"));
    }

    // ---------- shops ----------

    @Test
    void theOwnerSeesEachShopAndTheWholeBusiness() throws Exception {
        Shop limuru = secondShop("Limuru");
        openDay(cashierSession, 0).andExpect(status().isCreated());
        sale(cashierSession, line(sugar, "1"), pay("CASH", 19000));
        doPost(ownerSession, "/api/v1/shops/" + limuru.getId() + "/days", "{\"openingFloatMinor\":0}")
                .andExpect(status().isCreated());
        doPostWithKey(ownerSession, "/api/v1/shops/" + limuru.getId() + "/sales", java.util.UUID.randomUUID().toString(),
                "{\"lines\":[%s],\"allocations\":[%s]}".formatted(line(soda, "2"), pay("CASH", 10000)))
                .andExpect(status().isCreated());

        dashboard(ownerSession, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.shops.length()").value(2))
                .andExpect(jsonPath("$.byShop[0].name").value("Kikuyu"))
                .andExpect(jsonPath("$.byShop[0].totals.salesTotalMinor").value(19000))
                .andExpect(jsonPath("$.byShop[1].name").value("Limuru"))
                .andExpect(jsonPath("$.byShop[1].totals.salesTotalMinor").value(10000))
                .andExpect(jsonPath("$.totals.salesTotalMinor").value(29000));

        dashboard(ownerSession, "shopId=" + limuru.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.shops.length()").value(1))
                .andExpect(jsonPath("$.shops[0].name").value("Limuru"))
                .andExpect(jsonPath("$.totals.salesTotalMinor").value(10000))
                .andExpect(jsonPath("$.totals.costOfGoodsSoldMinor").value(4000));
    }

    @Test
    void deniOwedIsForTheWholeBusinessWhicheverShopIsPicked() throws Exception {
        Shop limuru = secondShop("Limuru");
        openDay(cashierSession, 0).andExpect(status().isCreated());
        deniSale(cashierSession, line(sugar, "1"), "Mama Rose", "0711000111", pay("DENI", 19000));

        dashboard(ownerSession, "shopId=" + limuru.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.deniSalesMinor").value(0))
                .andExpect(jsonPath("$.deni.outstandingMinor").value(19000))
                .andExpect(jsonPath("$.deni.overdueMinor").value(0))
                .andExpect(jsonPath("$.deni.customerCount").value(1));
    }

    // ---------- refusals ----------

    @Test
    void theDashboardRefusesWhatItCannotShow() throws Exception {
        dashboard(ownerSession, "period=year").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
        dashboard(ownerSession, "asOf=" + DAY1.plusDays(1)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DATE"));
        dashboard(ownerSession, "asOf=yesterday").andExpect(status().isBadRequest());
    }

    @Test
    void onlyTheBusinessOwnerSeesTheDashboard() throws Exception {
        twoBusyDays();

        dashboard(cashierSession, "").andExpect(status().isForbidden());
        dashboard(null, "").andExpect(status().isUnauthorized());
        dashboard(loginAs(OUTSIDER, PW), "").andExpect(status().isForbidden());
        dashboard(ownerSession, "shopId=" + outsiderShop.getId()).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // the outsider's own dashboard holds none of our trading
        doGet(loginAs(OUTSIDER, PW), "/api/v1/businesses/" + outsiderBusiness.getId() + "/dashboard?period=month")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops[0].name").value("Jirani Main"))
                .andExpect(jsonPath("$.totals.salesCount").value(0))
                .andExpect(jsonPath("$.deni.customerCount").value(0));
    }
}

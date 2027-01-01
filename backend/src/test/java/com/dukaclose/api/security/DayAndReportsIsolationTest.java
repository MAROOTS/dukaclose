package com.dukaclose.api.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.inventory.Item;
import com.dukaclose.api.inventory.StockInRequest;
import com.dukaclose.api.inventory.Unit;
import com.dukaclose.api.inventory.UpdateShopItemRequest;
import com.dukaclose.api.support.AbstractReportsApiTest;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Every endpoint added since Step 19 (cash counts, the close, closed days, carry-over, refunds, the dashboard,
 * the owner's boards, the drill-down lists and the history) tried by everyone who must not use it.
 *
 *   Duka Yetu ("ours"): shop Kikuyu, owner Akinyi, cashier Otieno. Yesterday closed, today open.
 *   Jirani Stores ("theirs"): shop Jirani Main, owner Jirani. Trading today too, with a deni customer.
 *
 * A stranger must learn nothing: a shop or business that is not theirs answers exactly like one that does not exist.
 */
class DayAndReportsIsolationTest extends AbstractReportsApiTest {

    private record Call(String method, String url, String body, boolean ownerOnly) {
        @Override public String toString() { return method + " " + url; }
    }

    private String ourSale, ourSaleLine, ourDebt;
    private String theirSale, theirDebt, theirCustomer;
    private MockHttpSession neighbour;

    @BeforeEach
    void bothBusinessesTrade() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        ourSale = sale(cashierSession, line(sugar, "1"), pay("CASH", 19000));
        String deni = deniSale(cashierSession, line(soda, "1"), "Mama Rose", "0711000111", pay("DENI", 5000));
        roseId = JsonPath.read(deni, "$.deni.customerId");
        ourDebt = debtIdOfSale(JsonPath.read(deni, "$.id"));
        closeTheDay();
        nextDay();
        openDay(cashierSession, 19000).andExpect(status().isCreated());
        ourSaleLine = saleLineIds(ourSale).get(0);

        neighbour = loginAs(OUTSIDER, PW);
        Item unga = items.saveAndFlush(new Item(outsiderBusiness.getId(), "Unga", Unit.PIECE, null, null));
        stockService.receive(outsider.getId(), outsiderShop.getId(), unga.getId(),
                new StockInRequest(UUID.randomUUID(), new BigDecimal("10"), null, 10000L, null));
        inventoryService.update(outsider.getId(), outsiderShop.getId(), unga.getId(),
                new UpdateShopItemRequest(15000L, null, BigDecimal.ZERO));
        String theirShop = "/api/v1/shops/" + outsiderShop.getId();
        doPost(neighbour, theirShop + "/days", "{\"openingFloatMinor\":0}").andExpect(status().isCreated());
        String theirs = doPostWithKey(neighbour, theirShop + "/sales", UUID.randomUUID().toString(), """
                {"lines":[%s],"allocations":[%s],"customer":{"name":"Baba Tom","phone":"0722000999"},"dueDate":"%s"}"""
                .formatted(line(unga, "1"), pay("DENI", 15000), today.plusDays(7)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        theirSale = JsonPath.read(theirs, "$.id");
        theirCustomer = JsonPath.read(theirs, "$.deni.customerId");
        theirDebt = debtIdOfSale(theirSale);
    }

    /** Everything, aimed at one shop and one business. Bodies are valid, so only access can refuse them. */
    private List<Call> calls(String shopId, String businessId) {
        String s = "/api/v1/shops/" + shopId;
        String b = "/api/v1/businesses/" + businessId;
        String refundBody = """
                {"lines":[%s],"payouts":[%s],"reason":"Customer brought it back"}"""
                .formatted(refundLine(ourSaleLine, "1", "RESTOCK"), pay("CASH", 19000));
        List<Call> calls = new ArrayList<>(List.of(
                new Call("GET", s + "/days/current", null, false),
                new Call("POST", s + "/days", "{\"openingFloatMinor\":0}", false),
                new Call("GET", s + "/days/current/close-preview", null, false),
                new Call("POST+KEY", s + "/days/current/cash-counts", "{\"countedMinor\":19000}", false),
                new Call("POST+KEY", s + "/days/current/close", "{\"cashCountId\":\"%s\",\"note\":null}"
                        .formatted(UUID.randomUUID()), false),
                new Call("GET", s + "/closes", null, false),
                new Call("GET", s + "/closes/" + DAY1, null, false),
                new Call("GET", s + "/sales/" + ourSale + "/refunds", null, false),
                new Call("POST", s + "/sales/" + ourSale + "/refunds/quote",
                        "{\"lines\":[%s]}".formatted(refundLine(ourSaleLine, "1", "RESTOCK")), true),
                new Call("POST+KEY", s + "/sales/" + ourSale + "/refunds", refundBody, true)));
        for (String report : List.of("/dashboard", "/dashboard?period=month", "/close-board", "/deni-ageing",
                "/low-stock", "/sales", "/discounts", "/money-movements", "/debt-payments", "/refunds", "/write-offs",
                "/stock-adjustments", "/audit-events")) {
            calls.add(new Call("GET", b + report, null, true));
        }
        calls.add(new Call("POST", b + "/debts/" + ourDebt + "/write-off", "{\"amountMinor\":null,\"reason\":\"Moved away\"}", true));
        calls.add(new Call("PUT", b + "/customers/" + roseId + "/credit-limit", "{\"creditLimitMinor\":100}", true));
        return calls;
    }

    private List<Call> ours() {
        return calls(shop.getId().toString(), business.getId().toString());
    }

    private ResultActions fire(MockHttpSession session, Call call) throws Exception {
        return switch (call.method()) {
            case "GET" -> doGet(session, call.url());
            case "POST" -> doPost(session, call.url(), call.body());
            case "POST+KEY" -> doPostWithKey(session, call.url(), UUID.randomUUID().toString(), call.body());
            case "PUT" -> doPut(session, call.url(), call.body());
            default -> throw new IllegalArgumentException(call.method());
        };
    }

    private int statusOf(MockHttpSession session, Call call) throws Exception {
        return fire(session, call).andReturn().getResponse().getStatus();
    }

    /** What our business holds that a stranger might try to change. */
    private List<Long> ourRecords() {
        em.flush();
        List<Long> counts = new ArrayList<>();
        for (String table : List.of("shop_days", "cash_counts", "day_closes", "sale_refunds", "debt_write_offs")) {
            counts.add(jdbc.queryForObject("select count(*) from " + table + " where business_id = ?", Long.class,
                    business.getId()));
        }
        counts.add(jdbc.queryForObject("select count(*) from customers where business_id = ? and credit_limit_minor is not null",
                Long.class, business.getId()));
        return counts;
    }

    // ---------- strangers ----------

    @Test
    void anotherBusinessesOwnerIsRefusedEverywhereAndChangesNothing() throws Exception {
        List<Long> before = ourRecords();

        for (Call call : ours()) {
            fire(neighbour, call).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        assertThat(ourRecords()).isEqualTo(before);
    }

    @Test
    void aShopOrBusinessThatIsNotYoursLooksExactlyLikeOneThatDoesNotExist() throws Exception {
        List<Call> real = ours();
        List<Call> made = calls(UUID.randomUUID().toString(), UUID.randomUUID().toString());
        for (int i = 0; i < real.size(); i++) {
            String foreign = fire(neighbour, real.get(i)).andReturn().getResponse().getContentAsString();
            String missing = fire(neighbour, made.get(i)).andReturn().getResponse().getContentAsString();
            assertThat(statusOf(neighbour, made.get(i))).as(made.get(i).toString())
                    .isEqualTo(statusOf(neighbour, real.get(i)));
            assertThat(JsonPath.<String>read(missing, "$.code")).as(real.get(i).toString())
                    .isEqualTo(JsonPath.read(foreign, "$.code"));
            assertThat(JsonPath.<String>read(missing, "$.message")).isEqualTo(JsonPath.read(foreign, "$.message"));
        }
    }

    @Test
    void nobodyGetsInWithoutLoggingIn() throws Exception {
        for (Call call : ours()) {
            fire(null, call).andExpect(status().isUnauthorized());
        }
    }

    // ---------- the shop's own cashier ----------

    @Test
    void theCashierIsKeptOutOfEverythingThatIsTheOwnersAlone() throws Exception {
        List<Long> before = ourRecords();

        for (Call call : ours()) {
            if (call.ownerOnly()) {
                assertThat(statusOf(cashierSession, call)).as(call.toString()).isEqualTo(403);
            }
        }
        assertThat(ourRecords()).isEqualTo(before);
        // and what the cashier may do still works for them
        doGet(cashierSession, shopUrl() + "/closes/" + DAY1).andExpect(status().isOk())
                .andExpect(jsonPath("$.snapshot.profit").doesNotExist());
        doGet(cashierSession, shopUrl() + "/sales/" + ourSale + "/refunds").andExpect(status().isOk());
    }

    // ---------- our own owner, with someone else's ids ----------

    @Test
    void anOwnerCannotReachIntoAnotherBusinessThroughTheirOwn() throws Exception {
        // a shop filter naming their shop
        for (String report : List.of("/dashboard", "/low-stock", "/sales", "/discounts", "/money-movements", "/debt-payments",
                "/refunds", "/write-offs", "/stock-adjustments", "/audit-events")) {
            report(ownerSession, report + "?shopId=" + outsiderShop.getId()).andExpect(status().isForbidden());
        }
        // their sale, debt and customer through our shop and business
        doGet(ownerSession, shopUrl() + "/sales/" + theirSale + "/refunds").andExpect(status().isNotFound());
        writeOff(theirDebt, null).andExpect(status().isNotFound());
        doPut(ownerSession, businessUrl() + "/customers/" + theirCustomer + "/credit-limit", "{\"creditLimitMinor\":100}")
                .andExpect(status().isNotFound());

        em.flush();
        assertThat(jdbc.queryForObject("select count(*) from debt_write_offs", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select credit_limit_minor from customers where id = ?::uuid", Long.class,
                theirCustomer)).isNull();
    }

    @Test
    void eachBusinessesReportsHoldOnlyItsOwnTrading() throws Exception {
        report(ownerSession, "/sales?from=" + DAY1).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[*].shopName").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is("Kikuyu"))));
        report(ownerSession, "/deni-ageing").andExpect(status().isOk())
                .andExpect(jsonPath("$.customerCount").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Mama Rose"));

        String theirs = "/api/v1/businesses/" + outsiderBusiness.getId();
        doGet(neighbour, theirs + "/dashboard").andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.salesTotalMinor").value(15000))
                .andExpect(jsonPath("$.deni.outstandingMinor").value(15000))
                .andExpect(jsonPath("$.deni.customerCount").value(1));
        doGet(neighbour, theirs + "/sales").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].shopName").value("Jirani Main"));
        doGet(neighbour, theirs + "/close-board").andExpect(status().isOk())
                .andExpect(jsonPath("$.shops.length()").value(1))
                .andExpect(jsonPath("$.recentCloses.length()").value(0));
        doGet(neighbour, theirs + "/low-stock").andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].itemName").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.hasItem("Sugar"))));
    }
}

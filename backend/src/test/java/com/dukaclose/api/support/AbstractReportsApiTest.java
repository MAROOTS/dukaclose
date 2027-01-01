package com.dukaclose.api.support;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.business.Shop;
import com.dukaclose.api.inventory.Item;
import com.dukaclose.api.inventory.StockInRequest;
import com.dukaclose.api.inventory.UpdateShopItemRequest;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/**
 * The day world, plus what the owner's reports need: refunds, write-offs, stock adjustments, reversals,
 * a second shop, and one scripted two-day story whose every figure is worked out by hand below.
 */
public abstract class AbstractReportsApiTest extends AbstractDayApiTest {

    /** Tuesday, the second day of the story. DAY1 is a Monday, so both fall in the week that starts Sunday 1 November. */
    protected static final LocalDate DAY2 = DAY1.plusDays(1);

    // ------------------------------------------------------------------ URLs

    protected String businessUrl() {
        return "/api/v1/businesses/" + business.getId();
    }

    protected ResultActions report(MockHttpSession session, String path) throws Exception {
        return doGet(session, businessUrl() + path);
    }

    protected ResultActions dashboard(MockHttpSession session, String query) throws Exception {
        return report(session, "/dashboard" + (query.isEmpty() ? "" : "?" + query));
    }

    // ------------------------------------------------------------------ more of the shop's records

    protected static String refundLine(String saleLineId, String quantity, String disposition) {
        return "{\"saleLineId\":\"%s\",\"quantity\":%s,\"disposition\":\"%s\"}".formatted(saleLineId, quantity, disposition);
    }

    /** The owner refunds part of an earlier day's sale. Returns the refund's id. */
    protected String refund(String saleId, String lines, String... payouts) throws Exception {
        return read(doPostWithKey(ownerSession, shopUrl() + "/sales/" + saleId + "/refunds", UUID.randomUUID().toString(),
                "{\"lines\":[%s],\"payouts\":[%s],\"reason\":\"Customer brought it back\"}"
                        .formatted(lines, String.join(",", payouts)))
                .andExpect(status().isCreated()), "$.id");
    }

    /** The ids of a sale's lines, in the order they were sold. */
    protected List<String> saleLineIds(String saleId) throws Exception {
        return JsonPath.read(doGet(ownerSession, shopUrl() + "/sales/" + saleId + "/refunds")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.lines[*].saleLineId");
    }

    /** A deni sale with a chosen due date. Returns the customer's id. */
    protected String deniDue(String lines, String name, String phone, LocalDate dueDate, String... payments)
            throws Exception {
        String json = doPostWithKey(cashierSession, shopUrl() + "/sales", UUID.randomUUID().toString(), """
                {"lines":[%s],"allocations":[%s],"customer":{"name":"%s","phone":"%s"},"dueDate":"%s"}"""
                .formatted(lines, String.join(",", payments), name, phone, dueDate))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.deni.customerId");
    }

    protected String debtIdOfSale(String saleId) {
        em.flush();
        return jdbc.queryForObject("select id::text from customer_debts where sale_id = ?::uuid", String.class, saleId);
    }

    /** The owner writes off a debt: all of what is left when amountMinor is null. */
    protected ResultActions writeOff(String debtId, Long amountMinor) throws Exception {
        return doPost(ownerSession, businessUrl() + "/debts/" + debtId + "/write-off",
                "{\"amountMinor\":%s,\"reason\":\"Moved away, cannot pay\"}".formatted(amountMinor));
    }

    protected ResultActions adjust(Item item, String quantityDelta, String reason) throws Exception {
        return doPost(ownerSession, shopUrl() + "/inventory/" + item.getId() + "/adjustments",
                "{\"requestId\":\"%s\",\"quantityDelta\":%s,\"reason\":\"%s\",\"note\":\"Shelf check\"}"
                        .formatted(UUID.randomUUID(), quantityDelta, reason));
    }

    protected ResultActions reverseMoney(String movementId) throws Exception {
        return doPost(ownerSession, shopUrl() + "/money-movements/" + movementId + "/reverse",
                "{\"reason\":\"Entered twice\"}");
    }

    protected ResultActions reversePayment(String paymentId) throws Exception {
        return doPost(ownerSession, shopUrl() + "/debt-payments/" + paymentId + "/reverse",
                "{\"reason\":\"Entered twice\"}");
    }

    /** A second shop in the same business, with 20 sodas at KSh 20 each, selling at KSh 50. */
    protected Shop secondShop(String name) {
        onPlan(business, "GROWTH");
        Shop second = shops.saveAndFlush(new Shop(business.getId(), name));
        stockService.receive(owner.getId(), second.getId(), soda.getId(),
                new StockInRequest(UUID.randomUUID(), new BigDecimal("20"), null, 40000L, null));
        inventoryService.update(owner.getId(), second.getId(), soda.getId(),
                new UpdateShopItemRequest(5000L, null, BigDecimal.ZERO));
        return second;
    }

    // ------------------------------------------------------------------ the story

    protected String yesterdaysCashSale, roseSale, roseId;

    /**
     * Day one (Monday 2 November), float KSh 200:
     *   2 kg sugar for KSh 380 cash, and 3 sodas for KSh 150 on deni to Mama Rose, due in a week.
     *   Closed on the KSh 580 expected.
     *
     * Day two (Tuesday 3 November), float KSh 580:
     *   1 kg sugar KSh 190 by Pochi, 2 sodas KSh 100 by Till, 1 soda KSh 50 cash that is then reversed.
     *   Mama Rose repays KSh 50 cash, and KSh 20 by Pochi that is then reversed.
     *   1 kg of yesterday's cash sugar is refunded in cash (KSh 190) and goes back on the shelf.
     *   Lunch KSh 30 cash, transport KSh 10 cash (reversed), a stock purchase KSh 200 by Pochi.
     *   The owner writes off the KSh 100 Mama Rose still owes.
     *   1 soda is damaged (KSh 20 at cost) and half a kilo of sugar is found.
     *   Closed on the KSh 410 expected: 580 + 50 repaid - 30 lunch - 190 refunded.
     */
    protected void twoBusyDays() throws Exception {
        openDay(cashierSession, 20000).andExpect(status().isCreated());
        yesterdaysCashSale = sale(cashierSession, line(sugar, "2"), pay("CASH", 38000));
        String json = deniSale(cashierSession, line(soda, "3"), "Mama Rose", "0711000111", pay("DENI", 15000));
        roseSale = JsonPath.read(json, "$.id");
        roseId = JsonPath.read(json, "$.deni.customerId");
        closeTheDay();

        nextDay();
        openDay(cashierSession, 58000).andExpect(status().isCreated());
        sale(cashierSession, line(sugar, "1"), pay("POCHI", 19000));
        sale(cashierSession, line(soda, "2"), pay("TILL", 10000));
        reverseSale(ownerSession, sale(cashierSession, line(soda, "1"), pay("CASH", 5000))).andExpect(status().isOk());

        repay(cashierSession, roseId, "CASH", 5000).andExpect(status().isCreated());
        reversePayment(read(repay(cashierSession, roseId, "POCHI", 2000).andExpect(status().isCreated()), "$.id"))
                .andExpect(status().isOk());

        refund(yesterdaysCashSale, refundLine(saleLineIds(yesterdaysCashSale).get(0), "1", "RESTOCK"),
                pay("CASH", 19000));

        money(cashierSession, "LUNCH", "CASH", 3000).andExpect(status().isCreated());
        reverseMoney(read(money(cashierSession, "TRANSPORT", "CASH", 1000).andExpect(status().isCreated()), "$.id"))
                .andExpect(status().isOk());
        money(ownerSession, "STOCK_PURCHASE", "POCHI", 20000).andExpect(status().isCreated());

        writeOff(debtIdOfSale(roseSale), null).andExpect(status().isCreated());

        adjust(soda, "-1", "DAMAGED").andExpect(status().isCreated());
        adjust(sugar, "0.5", "FOUND").andExpect(status().isCreated());

        closeTheDay();
    }
}

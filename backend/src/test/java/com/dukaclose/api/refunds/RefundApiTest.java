package com.dukaclose.api.refunds;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.support.AbstractDayApiTest;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Refunds of an earlier day's sale, recorded on today's book: priced from the original sale, never more than was
 * sold, deni settled first, goods back on the shelf or written off, and the money showing in tonight's close.
 */
class RefundApiTest extends AbstractDayApiTest {

    private String saleId;
    private String sugarLine, sodaLine;

    /**
     * Day one: 2 kg sugar (380) and 3 sodas (150) sold for KSh 530 cash, and the day closed on KSh 530.
     * Day two: opened with that KSh 530 as the float. Refunds happen on day two.
     */
    private void soldYesterday() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        saleId = sale(cashierSession, lines(line(sugar, "2"), line(soda, "3")), pay("CASH", 53000));
        closeTheDay();
        nextDay();
        openDay(cashierSession, 53000).andExpect(status().isCreated());
        readLines();
    }

    /** The sale's line ids, which refunds point at. Sugar is always the first line; some sales have no soda. */
    private void readLines() throws Exception {
        String options = options(ownerSession).andReturn().getResponse().getContentAsString();
        java.util.List<String> ids = JsonPath.read(options, "$.lines[*].saleLineId");
        sugarLine = ids.get(0);
        sodaLine = ids.size() > 1 ? ids.get(1) : null;
    }

    private String refundsUrl() {
        return shopUrl() + "/sales/" + saleId + "/refunds";
    }

    private ResultActions options(MockHttpSession session) throws Exception {
        return doGet(session, refundsUrl());
    }

    private static String refundLine(String saleLineId, String quantity, String disposition) {
        return "{\"saleLineId\":\"%s\",\"quantity\":%s,\"disposition\":\"%s\"}".formatted(saleLineId, quantity, disposition);
    }

    private static String payout(String method, long amountMinor) {
        return "{\"method\":\"%s\",\"amountMinor\":%d}".formatted(method, amountMinor);
    }

    private static String body(String lines, String payouts, String reason) {
        return "{\"lines\":[%s],\"payouts\":[%s],\"reason\":\"%s\"}".formatted(lines, payouts, reason);
    }

    private ResultActions refund(MockHttpSession session, String lines, String payouts) throws Exception {
        return refundWithKey(session, UUID.randomUUID().toString(), body(lines, payouts, "Customer brought it back"));
    }

    private ResultActions refundWithKey(MockHttpSession session, String key, String body) throws Exception {
        return doPostWithKey(session, refundsUrl(), key, body);
    }

    private ResultActions quote(String lines) throws Exception {
        return doPost(ownerSession, refundsUrl() + "/quote", "{\"lines\":[%s]}".formatted(lines));
    }

    // ---------- what can be refunded ----------

    @Test
    void theOptionsShowWhatWasSoldAndWhatCanStillComeBack() throws Exception {
        soldYesterday();

        options(cashierSession).andExpect(status().isOk())                  // anyone on the shop may look
                .andExpect(jsonPath("$.refundable").value(true))
                .andExpect(jsonPath("$.blockedReason").doesNotExist())
                .andExpect(jsonPath("$.saleTotalMinor").value(53000))
                .andExpect(jsonPath("$.debtOutstandingMinor").value(0))
                .andExpect(jsonPath("$.lines[0].name").value("Sugar"))
                .andExpect(jsonPath("$.lines[0].soldQuantity").value(2))
                .andExpect(jsonPath("$.lines[0].refundableQuantity").value(2))
                .andExpect(jsonPath("$.lines[1].name").value("Soda"))
                .andExpect(jsonPath("$.lines[1].refundableQuantity").value(3))
                .andExpect(jsonPath("$.refunds.length()").value(0));
    }

    // ---------- a full refund ----------

    @Test
    void aFullRefundPaysBackPutsTheGoodsBackAndShowsInTonightsClose() throws Exception {
        soldYesterday();

        refund(ownerSession, lines(refundLine(sugarLine, "2", "RESTOCK"), refundLine(sodaLine, "3", "RESTOCK")),
                payout("CASH", 53000)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalMinor").value(53000))
                .andExpect(jsonPath("$.debtCreditMinor").value(0))
                .andExpect(jsonPath("$.businessDate").value(DAY1.plusDays(1).toString()))
                .andExpect(jsonPath("$.saleDate").value(DAY1.toString()))
                .andExpect(jsonPath("$.receiptNo").value(1))
                .andExpect(jsonPath("$.refundedByName").value("Akinyi"))
                .andExpect(jsonPath("$.payouts[0].method").value("CASH"))
                .andExpect(jsonPath("$.payouts[0].amountMinor").value(53000));

        assertThat(onHand(sugar)).isEqualByComparingTo("50");
        assertThat(onHand(soda)).isEqualByComparingTo("48");
        options(ownerSession).andExpect(jsonPath("$.lines[0].refundableQuantity").value(0))
                .andExpect(jsonPath("$.lines[1].refundableQuantity").value(0))
                .andExpect(jsonPath("$.refunds.length()").value(1));

        // tonight: the cash paid back leaves the drawer, and the sale's profit comes back out
        preview(ownerSession)
                .andExpect(jsonPath("$.refunds.count").value(1))
                .andExpect(jsonPath("$.refunds.totalMinor").value(53000))
                .andExpect(jsonPath("$.refunds.cashMinor").value(53000))
                .andExpect(jsonPath("$.drawer.cashRefundsMinor").value(53000))
                .andExpect(jsonPath("$.drawer.expectedMinor").value(0))
                .andExpect(jsonPath("$.sales.totalMinor").value(0))                  // a refund is not a negative sale
                .andExpect(jsonPath("$.profit.netSalesMinor").value(-53000))
                .andExpect(jsonPath("$.profit.costOfGoodsSoldMinor").value(-30000))  // 2 kg at 120 and 3 at 20 back on the shelf
                .andExpect(jsonPath("$.profit.grossProfitMinor").value(-23000));

        refund(ownerSession, refundLine(sodaLine, "1", "RESTOCK"), payout("CASH", 5000))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REFUND_EXCEEDS_SOLD"));
    }

    @Test
    void theMoneyCanGoBackSeveralWaysAndOnlyCashLeavesTheDrawer() throws Exception {
        soldYesterday();

        refund(ownerSession, refundLine(sugarLine, "2", "RESTOCK"), lines(payout("CASH", 18000), payout("POCHI", 20000)))
                .andExpect(status().isCreated());

        preview(ownerSession)
                .andExpect(jsonPath("$.refunds.cashMinor").value(18000))
                .andExpect(jsonPath("$.refunds.pochiMinor").value(20000))
                .andExpect(jsonPath("$.drawer.expectedMinor").value(35000));          // 530 float - 180 cash
    }

    // ---------- part of a sale ----------

    @Test
    void aPartialRefundIsPricedFromTheOriginalSaleNotTodaysPrice() throws Exception {
        soldYesterday();
        price(sugar, 25000);                                                          // sugar went up overnight

        quote(refundLine(sugarLine, "0.5", "RESTOCK")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMinor").value(9500))
                .andExpect(jsonPath("$.payoutMinor").value(9500));

        refund(ownerSession, refundLine(sugarLine, "0.5", "RESTOCK"), payout("CASH", 9500)).andExpect(status().isCreated());
        // what is left of the line returns exactly what is left of its money
        refund(ownerSession, refundLine(sugarLine, "1.5", "RESTOCK"), payout("CASH", 28500)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalMinor").value(28500));

        options(ownerSession).andExpect(jsonPath("$.lines[0].refundedQuantity").value(2))
                .andExpect(jsonPath("$.lines[0].refundableQuantity").value(0))
                .andExpect(jsonPath("$.lines[1].refundableQuantity").value(3));
        refund(ownerSession, refundLine(sugarLine, "0.1", "RESTOCK"), payout("CASH", 1900))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REFUND_EXCEEDS_SOLD"))
                .andExpect(jsonPath("$.message").value("Sugar: only 0 kg can still be refunded."));
    }

    @Test
    void goodsThrownAwayDoNotGoBackOnTheShelf() throws Exception {
        soldYesterday();

        refund(ownerSession, refundLine(sodaLine, "3", "WRITE_OFF"), payout("CASH", 15000)).andExpect(status().isCreated());

        assertThat(onHand(soda)).isEqualByComparingTo("45");
        preview(ownerSession)
                .andExpect(jsonPath("$.profit.netSalesMinor").value(-15000))
                .andExpect(jsonPath("$.profit.costOfGoodsSoldMinor").value(0));      // the sodas' cost is lost, not returned
    }

    // ---------- deni ----------

    @Test
    void whatTheCustomerStillOwesIsSettledBeforeAnyMoneyIsPaidBack() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        String deni = deniSale(cashierSession, line(sugar, "2"), "Mama Rose", "0711000111",
                pay("CASH", 10000), pay("DENI", 28000));
        saleId = JsonPath.read(deni, "$.id");
        closeTheDay();
        nextDay();
        openDay(cashierSession, 10000).andExpect(status().isCreated());
        readLines();
        options(ownerSession).andExpect(jsonPath("$.debtOutstandingMinor").value(28000));

        // 1 kg back (KSh 190): all of it comes off the KSh 280 she owes, nothing is paid out
        refund(ownerSession, refundLine(sugarLine, "1", "RESTOCK"), payout("CASH", 19000))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PAYOUT_MISMATCH"));
        refund(ownerSession, refundLine(sugarLine, "1", "RESTOCK"), "").andExpect(status().isCreated())
                .andExpect(jsonPath("$.debtCreditMinor").value(19000))
                .andExpect(jsonPath("$.payouts.length()").value(0));
        options(ownerSession).andExpect(jsonPath("$.debtOutstandingMinor").value(9000));

        // the other kg: KSh 90 clears her debt and KSh 100 goes back to her in cash
        quote(refundLine(sugarLine, "1", "RESTOCK")).andExpect(jsonPath("$.debtCreditMinor").value(9000))
                .andExpect(jsonPath("$.payoutMinor").value(10000));
        refund(ownerSession, refundLine(sugarLine, "1", "RESTOCK"), payout("CASH", 10000)).andExpect(status().isCreated());
        options(ownerSession).andExpect(jsonPath("$.debtOutstandingMinor").value(0));

        preview(ownerSession).andExpect(jsonPath("$.refunds.deniCreditMinor").value(28000))
                .andExpect(jsonPath("$.refunds.cashMinor").value(10000))
                .andExpect(jsonPath("$.deni.outstandingMinor").value(0));
    }

    // ---------- what is refused ----------

    @Test
    void onlyTheOwnerRefundsMoney() throws Exception {
        soldYesterday();

        refund(cashierSession, refundLine(sugarLine, "1", "RESTOCK"), payout("CASH", 19000)).andExpect(status().isForbidden());
        doPost(cashierSession, refundsUrl() + "/quote", "{\"lines\":[%s]}".formatted(refundLine(sugarLine, "1", "RESTOCK")))
                .andExpect(status().isForbidden());
    }

    @Test
    void aSaleFromTodayIsReversedNotRefunded() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        saleId = sale(cashierSession, line(sugar, "1"), pay("CASH", 19000));
        readLines();

        options(ownerSession).andExpect(jsonPath("$.refundable").value(false))
                .andExpect(jsonPath("$.blockedReason").value("SALE_DAY_OPEN"));
        refund(ownerSession, refundLine(sugarLine, "1", "RESTOCK"), payout("CASH", 19000))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SALE_DAY_OPEN"));
    }

    @Test
    void aReversedSaleHasNothingToRefund() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        saleId = sale(cashierSession, line(sugar, "1"), pay("CASH", 19000));
        reverseSale(ownerSession, saleId).andExpect(status().isOk());
        closeTheDay();
        nextDay();
        openDay(cashierSession, 0).andExpect(status().isCreated());
        readLines();

        options(ownerSession).andExpect(jsonPath("$.blockedReason").value("REVERSED"));
        refund(ownerSession, refundLine(sugarLine, "1", "RESTOCK"), payout("CASH", 19000))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SALE_REVERSED"));
    }

    @Test
    void aRefundIsRecordedOnTodaysBookSoADayMustBeOpen() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        saleId = sale(cashierSession, line(sugar, "1"), pay("CASH", 19000));
        closeTheDay();
        nextDay();                                                                    // not opened yet
        readLines();

        refund(ownerSession, refundLine(sugarLine, "1", "RESTOCK"), payout("CASH", 19000))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_OPEN_DAY"));
    }

    @Test
    void theRequestMustMakeSense() throws Exception {
        soldYesterday();
        String sugarOne = refundLine(sugarLine, "1", "RESTOCK");

        refundWithKey(ownerSession, UUID.randomUUID().toString(), body(sugarOne, payout("CASH", 19000), "ok"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REASON_REQUIRED"));
        refund(ownerSession, sugarOne, payout("CASH", 20000))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PAYOUT_MISMATCH"));
        refund(ownerSession, sugarOne, lines(payout("CASH", 9000), payout("CASH", 10000)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PAYOUT"));
        refund(ownerSession, lines(sugarOne, sugarOne), payout("CASH", 38000))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_LINES"));
        refund(ownerSession, refundLine(UUID.randomUUID().toString(), "1", "RESTOCK"), payout("CASH", 19000))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("LINE_NOT_FOUND"));
        refund(ownerSession, refundLine(sodaLine, "1.5", "RESTOCK"), payout("CASH", 7500))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_QUANTITY"));
        refund(ownerSession, refundLine(sugarLine, "0", "RESTOCK"), payout("CASH", 1))
                .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("select count(*) from sale_refunds where shop_id = ?", Integer.class, shop.getId()))
                .isZero();
        assertThat(onHand(sugar)).isEqualByComparingTo("48");
    }

    @Test
    void aRetriedRefundIsRecordedOnce() throws Exception {
        soldYesterday();
        String key = UUID.randomUUID().toString();
        String request = body(refundLine(sugarLine, "1", "RESTOCK"), payout("CASH", 19000), "Customer brought it back");

        String id = read(refundWithKey(ownerSession, key, request).andExpect(status().isCreated()), "$.id");
        refundWithKey(ownerSession, key, request).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        refundWithKey(ownerSession, key, body(refundLine(sugarLine, "2", "RESTOCK"), payout("CASH", 38000), "Customer brought it back"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));

        assertThat(onHand(sugar)).isEqualByComparingTo("49");
    }

    @Test
    void nobodyReachesAnotherBusinessesSale() throws Exception {
        soldYesterday();
        MockHttpSession outsiderSession = loginAs(OUTSIDER, PW);

        options(outsiderSession).andExpect(status().isForbidden());
        refund(outsiderSession, refundLine(sugarLine, "1", "RESTOCK"), payout("CASH", 19000)).andExpect(status().isForbidden());
        // through their own shop's address, our sale simply does not exist
        doGet(outsiderSession, "/api/v1/shops/" + outsiderShop.getId() + "/sales/" + saleId + "/refunds")
                .andExpect(status().isNotFound());
    }
}

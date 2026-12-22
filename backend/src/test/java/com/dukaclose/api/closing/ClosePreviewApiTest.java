package com.dukaclose.api.closing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.inventory.Item;
import com.dukaclose.api.inventory.Unit;
import com.dukaclose.api.support.AbstractDayApiTest;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** The evening report before closing: every kind of activity lands in the right box, and adds up. */
class ClosePreviewApiTest extends AbstractDayApiTest {

    /**
     * A busy day. Float KSh 500.
     *   Sale 1: 2 kg sugar, cash 380
     *   Sale 2: 4 sodas, Pochi 100 + Till 100
     *   Sale 3: 1 kg sugar, cash 90 + deni 100 to Mama Rose
     *   Sale 4: 1 soda, cash 50, then reversed
     *   Mama Rose repays 40 in cash
     *   Lunch 30 cash, stock bought 200 by Pochi, other cash received 70, float moved out 100
     */
    private String busyDay() throws Exception {
        openDay(cashierSession, 50000).andExpect(status().isCreated());
        sale(cashierSession, line(sugar, "2"), pay("CASH", 38000));
        sale(cashierSession, line(soda, "4"), pay("POCHI", 10000), pay("TILL", 10000));
        String deni = deniSale(cashierSession, line(sugar, "1"), "Mama Rose", "0711000111",
                pay("CASH", 9000), pay("DENI", 10000));
        String reversed = sale(cashierSession, line(soda, "1"), pay("CASH", 5000));
        reverseSale(ownerSession, reversed).andExpect(status().isOk());

        String customerId = JsonPath.read(deni, "$.deni.customerId");
        repay(cashierSession, customerId, "CASH", 4000).andExpect(status().isCreated());

        money(cashierSession, "LUNCH", "CASH", 3000).andExpect(status().isCreated());
        money(ownerSession, "STOCK_PURCHASE", "POCHI", 20000).andExpect(status().isCreated());
        money(cashierSession, "OTHER_CASH_RECEIVED", "CASH", 7000).andExpect(status().isCreated());
        money(ownerSession, "FLOAT_MOVEMENT", "CASH", 10000).andExpect(status().isCreated());
        return customerId;
    }

    @Test
    void salesAreSplitByHowTheyWerePaidAndReversedSalesStandApart() throws Exception {
        busyDay();

        preview(ownerSession).andExpect(status().isOk())
                .andExpect(jsonPath("$.businessDate").value(DAY1.toString()))
                .andExpect(jsonPath("$.stale").value(false))
                .andExpect(jsonPath("$.openedByName").value("Otieno"))
                .andExpect(jsonPath("$.sales.count").value(3))
                .andExpect(jsonPath("$.sales.totalMinor").value(77000))
                .andExpect(jsonPath("$.sales.cashMinor").value(47000))
                .andExpect(jsonPath("$.sales.pochiMinor").value(10000))
                .andExpect(jsonPath("$.sales.tillMinor").value(10000))
                .andExpect(jsonPath("$.sales.deniMinor").value(10000))
                .andExpect(jsonPath("$.sales.reversedCount").value(1))
                .andExpect(jsonPath("$.sales.reversedMinor").value(5000));
    }

    @Test
    void repaymentsAreMoneyInButNeverSales() throws Exception {
        busyDay();

        preview(ownerSession)
                .andExpect(jsonPath("$.collections.count").value(1))
                .andExpect(jsonPath("$.collections.cashMinor").value(4000))
                .andExpect(jsonPath("$.collections.totalMinor").value(4000))
                .andExpect(jsonPath("$.deni.newTodayMinor").value(10000))
                .andExpect(jsonPath("$.deni.newTodayCount").value(1))
                .andExpect(jsonPath("$.deni.collectedTodayMinor").value(4000))
                .andExpect(jsonPath("$.deni.outstandingMinor").value(6000))
                .andExpect(jsonPath("$.deni.customerCount").value(1));
    }

    @Test
    void moneyOutIsSplitIntoExpensesStockAndFloat() throws Exception {
        busyDay();

        preview(ownerSession)
                .andExpect(jsonPath("$.money.cashOutMinor").value(13000))                 // lunch + float, both cash
                .andExpect(jsonPath("$.money.operatingExpensesMinor").value(3000))       // only lunch is an expense
                .andExpect(jsonPath("$.money.stockPurchasesMinor").value(20000))
                .andExpect(jsonPath("$.money.floatMovementsMinor").value(10000))
                .andExpect(jsonPath("$.money.otherCashInMinor").value(7000))
                .andExpect(jsonPath("$.money.byCategory.length()").value(4));
    }

    @Test
    void theDrawerIsFloatPlusCashInMinusCashOut() throws Exception {
        busyDay();

        // 500 float + 470 cash sales + 40 cash repayment + 70 other cash - 130 cash out = 950
        preview(ownerSession)
                .andExpect(jsonPath("$.drawer.openingFloatMinor").value(50000))
                .andExpect(jsonPath("$.drawer.cashSalesMinor").value(47000))
                .andExpect(jsonPath("$.drawer.cashCollectionsMinor").value(4000))
                .andExpect(jsonPath("$.drawer.otherCashInMinor").value(7000))
                .andExpect(jsonPath("$.drawer.cashOutMinor").value(13000))
                .andExpect(jsonPath("$.drawer.expectedMinor").value(95000))
                .andExpect(jsonPath("$.drawer.countNumber").value(0))
                .andExpect(jsonPath("$.drawer.countedMinor").doesNotExist());
    }

    @Test
    void theOwnerSeesAProfitEstimateBuiltFromWhatTheGoodsCost() throws Exception {
        busyDay();

        // sold 3 kg sugar (cost 120 each) and 4 sodas (cost 20 each): cost of goods 440 against sales of 770
        preview(ownerSession)
                .andExpect(jsonPath("$.profit.netSalesMinor").value(77000))
                .andExpect(jsonPath("$.profit.costOfGoodsSoldMinor").value(44000))
                .andExpect(jsonPath("$.profit.grossProfitMinor").value(33000))
                .andExpect(jsonPath("$.profit.operatingExpensesMinor").value(3000))
                .andExpect(jsonPath("$.profit.estimatedProfitMinor").value(30000))
                .andExpect(jsonPath("$.stock.itemsSold[0].name").value("Sugar"))
                .andExpect(jsonPath("$.stock.itemsSold[0].totalMinor").value(57000))
                .andExpect(jsonPath("$.stock.itemsSold[1].name").value("Soda"))
                .andExpect(jsonPath("$.stock.itemsSold[1].totalMinor").value(20000));
    }

    @Test
    void aCashierNeverSeesProfitOrEveryoneElsesCounts() throws Exception {
        busyDay();
        count(ownerSession, 95000).andExpect(status().isCreated());

        String body = preview(cashierSession).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("profit\":{").doesNotContain("costOfGoodsSold").doesNotContain("unitCost");
        preview(cashierSession)
                .andExpect(jsonPath("$.profit").doesNotExist())
                .andExpect(jsonPath("$.counts").doesNotExist())
                .andExpect(jsonPath("$.sales.totalMinor").value(77000));       // the day's sales are everyone's business
    }

    @Test
    void itemsAtOrBelowTheirReorderLevelAreFlagged() throws Exception {
        price(soda, 5000, new BigDecimal("45"));
        Item salt = items.saveAndFlush(new Item(business.getId(), "Salt", Unit.PIECE, null, null));
        price(salt, 3000, new BigDecimal("5"));                                  // priced but never stocked: not low
        openDay(cashierSession, 0).andExpect(status().isCreated());
        preview(ownerSession).andExpect(jsonPath("$.stock.lowStock.length()").value(0));

        sale(cashierSession, line(soda, "3"), pay("CASH", 15000));                // 48 -> 45: at the level

        preview(ownerSession).andExpect(jsonPath("$.stock.lowStock.length()").value(1))
                .andExpect(jsonPath("$.stock.lowStock[0].name").value("Soda"))
                .andExpect(jsonPath("$.stock.lowStock[0].onHand").value(45));
    }

    @Test
    void anythingThatMovesMoneyChangesTheFingerprintAndStockDeliveriesDoNot() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        String before = read(preview(ownerSession), "$.activityToken");

        receive(soda, "12", 24000);                                               // a delivery: no money moved
        assertThat(read(preview(ownerSession), "$.activityToken")).isEqualTo(before);

        sale(cashierSession, line(soda, "1"), pay("CASH", 5000));
        String afterSale = read(preview(ownerSession), "$.activityToken");
        assertThat(afterSale).isNotEqualTo(before);

        money(cashierSession, "TRANSPORT", "CASH", 1000).andExpect(status().isCreated());
        assertThat(read(preview(ownerSession), "$.activityToken")).isNotEqualTo(afterSale);
    }

    @Test
    void aDayLeftOpenOvernightIsMarkedStale() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        nextDay();

        preview(cashierSession).andExpect(jsonPath("$.businessDate").value(DAY1.toString()))
                .andExpect(jsonPath("$.stale").value(true));
    }

    @Test
    void thereIsNothingToPreviewWithoutAnOpenDay() throws Exception {
        preview(ownerSession).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_OPEN_DAY"));
    }
}

package com.dukaclose.api.sales;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.day.BusinessClock;
import com.dukaclose.api.inventory.Item;
import com.dukaclose.api.support.AbstractReportsApiTest;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Bargaining. The owner allows it per item by setting a lowest price; the cashier then says what was agreed for the line.
 * Here sodas sell at KSh 50 and may go down to KSh 30. Sugar has no lowest price, so its price is fixed.
 */
class BargainingApiTest extends AbstractReportsApiTest {

    @BeforeEach
    void sodasCanBeBargained() throws Exception {
        setPrices(ownerSession, soda, "5000", "3000").andExpect(status().isOk())
                .andExpect(jsonPath("$.lowestPriceMinor").value(3000));
    }

    private ResultActions setPrices(MockHttpSession session, Item item, String price, String lowest) throws Exception {
        return doPut(session, shopUrl() + "/inventory/" + item.getId(),
                "{\"priceMinor\":%s,\"lowestPriceMinor\":%s,\"reorderLevel\":0}".formatted(price, lowest));
    }

    private static String agreed(Item item, String quantity, long totalMinor) {
        return "{\"itemId\":\"%s\",\"quantity\":%s,\"agreedTotalMinor\":%d}".formatted(item.getId(), quantity, totalMinor);
    }

    private void open() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
    }

    // ---------- selling ----------

    @Test
    void aCashierSellsAtTheAgreedPriceAndTheDiscountIsKept() throws Exception {
        open();
        sell(cashierSession, lines(agreed(soda, "2", 8000), line(sugar, "1")), pay("CASH", 27000))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalMinor").value(27000))
                .andExpect(jsonPath("$.lines[0].unitPriceMinor").value(4000))
                .andExpect(jsonPath("$.lines[0].lineTotalMinor").value(8000))
                .andExpect(jsonPath("$.lines[0].normalPriceMinor").value(5000))
                .andExpect(jsonPath("$.lines[0].discountMinor").value(2000))
                .andExpect(jsonPath("$.lines[1].normalPriceMinor").isEmpty())
                .andExpect(jsonPath("$.lines[1].discountMinor").value(0));

        assertThat(expectedCash()).isEqualTo(27000);          // the drawer expects what was really paid
        assertThat(onHand(soda)).isEqualByComparingTo("46");
    }

    @Test
    void theLowestPriceItselfIsAllowedAndOneCentLessIsNot() throws Exception {
        open();
        sell(cashierSession, agreed(soda, "2", 6000), pay("CASH", 6000)).andExpect(status().isCreated());
        sell(cashierSession, agreed(soda, "2", 5999), pay("CASH", 5999)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRICE_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message").value(containsString("lowest")));
        // the owner follows the same rule: they can change the lowest price, and that is written down
        sell(ownerSession, agreed(soda, "2", 5999), pay("CASH", 5999)).andExpect(status().isConflict());
        assertThat(onHand(soda)).isEqualByComparingTo("46");  // only the first sale took stock
    }

    @Test
    void aPriceAboveNormalIsRefusedAndTheNormalPriceIsNotADiscount() throws Exception {
        open();
        sell(cashierSession, agreed(soda, "1", 5001), pay("CASH", 5001)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRICE_NOT_ALLOWED"));
        sell(cashierSession, agreed(soda, "1", 5000), pay("CASH", 5000)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.lines[0].normalPriceMinor").isEmpty())
                .andExpect(jsonPath("$.lines[0].discountMinor").value(0));
    }

    @Test
    void aFixedPriceCannotBeBargained() throws Exception {
        open();
        sell(cashierSession, agreed(sugar, "1", 18000), pay("CASH", 18000)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRICE_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message").value(containsString("fixed price")));
        assertThat(onHand(sugar)).isEqualByComparingTo("50");
    }

    @Test
    void zeroAndNegativeAgreedPricesAreRefused() throws Exception {
        open();
        for (long bad : List.of(0L, -100L)) {
            sell(cashierSession, agreed(soda, "1", bad), pay("CASH", 5000)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void weighedGoodsAreAgreedForTheWholeLine() throws Exception {
        setPrices(ownerSession, sugar, "19000", "15000").andExpect(status().isOk());
        open();
        // 2.5 kg is normally 475, and at least 375
        sell(cashierSession, agreed(sugar, "2.5", 37499), pay("CASH", 37499)).andExpect(status().isConflict());
        sell(cashierSession, agreed(sugar, "2.5", 40000), pay("CASH", 40000)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.lines[0].unitPriceMinor").value(16000))
                .andExpect(jsonPath("$.lines[0].discountMinor").value(7500));
    }

    @Test
    void sendingTheSameBargainTwiceRecordsItOnceAndADifferentPriceIsAConflict() throws Exception {
        open();
        String key = UUID.randomUUID().toString();
        String body = "{\"lines\":[%s],\"allocations\":[%s]}";
        String first = read(doPostWithKey(cashierSession, shopUrl() + "/sales", key,
                body.formatted(agreed(soda, "2", 8000), pay("CASH", 8000))).andExpect(status().isCreated()), "$.id");
        assertThat(read(doPostWithKey(cashierSession, shopUrl() + "/sales", key,
                body.formatted(agreed(soda, "2", 8000), pay("CASH", 8000))), "$.id")).isEqualTo(first);
        doPostWithKey(cashierSession, shopUrl() + "/sales", key,
                body.formatted(agreed(soda, "2", 9000), pay("CASH", 9000))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
        assertThat(onHand(soda)).isEqualByComparingTo("46");
    }

    @Test
    void aBargainOnDeniOwesOnlyTheAgreedAmount() throws Exception {
        open();
        String json = deniSale(cashierSession, agreed(soda, "2", 7000), "Mama Rose", "0711000111", pay("DENI", 7000));
        assertThat((Integer) JsonPath.read(json, "$.deni.customerOutstandingMinor")).isEqualTo(7000);
    }

    @Test
    void refundingABargainPieceByPieceGivesBackExactlyWhatWasPaid() throws Exception {
        open();
        // three sodas for KSh 100: 33.33 each, and the odd cent comes back with the last one
        String saleId = sale(cashierSession, agreed(soda, "3", 10000), pay("CASH", 10000));
        closeTheDay();
        nextDay();
        openDay(cashierSession, 10000).andExpect(status().isCreated());

        String lineId = saleLineIds(saleId).get(0);
        refund(saleId, refundLine(lineId, "1", "RESTOCK"), pay("CASH", 3333));
        refund(saleId, refundLine(lineId, "1", "RESTOCK"), pay("CASH", 3333));
        refund(saleId, refundLine(lineId, "1", "RESTOCK"), pay("CASH", 3334));
        assertThat(expectedCash()).isZero();
        assertThat(onHand(soda)).isEqualByComparingTo("48");
    }

    // ---------- the owner's limits ----------

    @Test
    void theLowestPriceMustLeaveRoomToBargain() throws Exception {
        for (String bad : List.of("5000", "6000")) {
            setPrices(ownerSession, soda, "5000", bad).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_LOWEST_PRICE"));
        }
        setPrices(ownerSession, soda, "5000", "0").andExpect(status().isBadRequest());
        setPrices(cashierSession, soda, "5000", "100").andExpect(status().isForbidden());
    }

    @Test
    void cashiersSeeHowFarTheyMayGoAndLeavingItOutFixesThePriceAgain() throws Exception {
        doGet(cashierSession, shopUrl() + "/inventory").andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Soda')].lowestPriceMinor").value(3000))
                .andExpect(jsonPath("$[?(@.name == 'Soda')].averageCostMinor").value((Object) null));

        doPut(ownerSession, shopUrl() + "/inventory/" + soda.getId(), "{\"priceMinor\":5000,\"reorderLevel\":0}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.lowestPriceMinor").isEmpty());
        open();
        sell(cashierSession, agreed(soda, "1", 4000), pay("CASH", 4000)).andExpect(status().isConflict());
    }

    @Test
    void aNewItemCanStartWithALowestPrice() throws Exception {
        String url = businessUrl() + "/items";
        String body = "{\"name\":\"%s\",\"unit\":\"PIECE\",\"initialPriceMinor\":%s,\"lowestPriceMinor\":%s}";
        doPost(ownerSession, url, body.formatted("Shoes 42", "300000", "250000")).andExpect(status().isCreated());
        doGet(ownerSession, shopUrl() + "/inventory")
                .andExpect(jsonPath("$[?(@.name == 'Shoes 42')].lowestPriceMinor").value(250000));
        doPost(ownerSession, url, body.formatted("Shoes 43", "300000", "300000")).andExpect(status().isBadRequest());
        doPost(ownerSession, url, body.formatted("Shoes 43", "null", "300000")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_LOWEST_PRICE"));
    }

    @Test
    void changingTheLowestPriceIsInTheHistory() throws Exception {
        today = LocalDate.now(BusinessClock.ZONE);                 // changes are stamped with the real time
        setPrices(ownerSession, soda, "5000", "3500").andExpect(status().isOk());
        setPrices(ownerSession, soda, "5000", "3500").andExpect(status().isOk());       // changes nothing, so not an event
        report(ownerSession, "/audit-events?kind=PRICE_CHANGED").andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.details.after.lowestPriceMinor == 3500)].details.before.lowestPriceMinor").value(3000))
                .andExpect(jsonPath("$.items[?(@.details.after.lowestPriceMinor == 3500)].details.after.priceMinor").value(5000));
    }

    // ---------- what the owner sees ----------

    @Test
    void theOwnerSeesEveryDiscountAndTheListAddsUpToTheOverview() throws Exception {
        open();
        sale(cashierSession, agreed(soda, "2", 8000), pay("CASH", 8000));                 // 20 off
        sale(ownerSession, lines(agreed(soda, "1", 3500), line(sugar, "1")), pay("TILL", 22500));   // 15 off
        sale(cashierSession, line(soda, "1"), pay("CASH", 5000));                         // the normal price: not listed
        String mistake = sale(cashierSession, agreed(soda, "1", 3000), pay("CASH", 3000));
        reverseSale(ownerSession, mistake).andExpect(status().isOk());                    // listed, not added

        dashboard(ownerSession, "period=today").andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.discountsMinor").value(3500))
                .andExpect(jsonPath("$.totals.salesTotalMinor").value(35500))
                // profit uses what was paid: 355 less 4 sodas at 20 and a kilo of sugar at 120
                .andExpect(jsonPath("$.totals.grossProfitMinor").value(35500 - 4 * 2000 - 12000));

        report(ownerSession, "/discounts").andExpect(status().isOk())
                .andExpect(jsonPath("$.summaryMinor").value(3500))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.items[0].reversed").value(true))
                .andExpect(jsonPath("$.items[1].cashierName").value("Akinyi"))
                .andExpect(jsonPath("$.items[2].cashierName").value("Otieno"))
                .andExpect(jsonPath("$.items[2].itemName").value("Soda"))
                .andExpect(jsonPath("$.items[2].normalTotalMinor").value(10000))
                .andExpect(jsonPath("$.items[2].agreedTotalMinor").value(8000))
                .andExpect(jsonPath("$.items[2].discountMinor").value(2000));
        report(cashierSession, "/discounts").andExpect(status().isForbidden());
    }

    // ---------- the import ----------

    private ResultActions importCsv(String csv) throws Exception {
        return doPost(ownerSession, shopUrl() + "/inventory/import?commit=true", "{\"importId\":\"%s\",\"csv\":\"%s\"}"
                .formatted(UUID.randomUUID(), csv.replace("\n", "\\n"))).andExpect(status().isOk());
    }

    @Test
    void theImportTakesALowestPriceAndKeepsTheTwoPricesInOrder() throws Exception {
        importCsv("name,unit,price,lowest price\nShoes 42,piece,3000,2500\nSoda,piece,60,\n")
                .andExpect(jsonPath("$.committed").value(true));
        doGet(ownerSession, shopUrl() + "/inventory")
                .andExpect(jsonPath("$[?(@.name == 'Shoes 42')].lowestPriceMinor").value(250000))
                .andExpect(jsonPath("$[?(@.name == 'Soda')].priceMinor").value(6000))
                .andExpect(jsonPath("$[?(@.name == 'Soda')].lowestPriceMinor").value(3000));       // an empty cell keeps it

        importCsv("name,unit,price,min_price\nShoes 43,piece,3000,3000\nShoes 44,piece,,2000\nSoda,piece,25,\nRice,kg,100,cheap\n")
                .andExpect(jsonPath("$.committed").value(false))
                .andExpect(jsonPath("$.errorCount").value(4))
                .andExpect(jsonPath("$.errors[2].message").value(containsString("has a lowest price of KSh 30")));
    }
}

package com.dukaclose.api.reports;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.business.Shop;
import com.dukaclose.api.inventory.Item;
import com.dukaclose.api.inventory.StockInRequest;
import com.dukaclose.api.inventory.Unit;
import com.dukaclose.api.inventory.UpdateShopItemRequest;
import com.dukaclose.api.support.AbstractReportsApiTest;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The owner's three boards: where every shop's day stands, who owes what and for how long, and what is running low. */
class OwnerBoardsApiTest extends AbstractReportsApiTest {

    private String shopDaysUrl(Shop s) {
        return "/api/v1/shops/" + s.getId() + "/days";
    }

    // ---------- the close board ----------

    @Test
    void theCloseBoardShowsWhereEveryShopsDayStands() throws Exception {
        Shop limuru = secondShop("Limuru");
        Shop old = shops.saveAndFlush(new Shop(business.getId(), "Old Town"));
        jdbc.update("update shops set status = 'INACTIVE' where id = ?", old.getId());
        em.clear();                                         // so the change made behind its back is read fresh

        report(ownerSession, "/close-board").andExpect(status().isOk())
                .andExpect(jsonPath("$.today").value(DAY1.toString()))
                .andExpect(jsonPath("$.days").value(30))
                .andExpect(jsonPath("$.shops.length()").value(2))                        // a closed-down shop is not on the board
                .andExpect(jsonPath("$.shops[0].shopName").value("Kikuyu"))
                .andExpect(jsonPath("$.shops[0].state").value("NOT_OPEN"))
                .andExpect(jsonPath("$.shops[0].lastClose").doesNotExist())
                .andExpect(jsonPath("$.shops[1].shopName").value("Limuru"))
                .andExpect(jsonPath("$.needsCloseCount").value(0))
                .andExpect(jsonPath("$.recentCloses.length()").value(0));

        // Kikuyu trades and closes KSh 10 short; Limuru opens and is never closed
        openDay(cashierSession, 0).andExpect(status().isCreated());
        sale(cashierSession, line(sugar, "1"), pay("CASH", 19000));
        close(ownerSession, countId(ownerSession, 18000), "Ten bob missing").andExpect(status().isCreated());
        doPost(ownerSession, shopDaysUrl(limuru), "{\"openingFloatMinor\":5000}").andExpect(status().isCreated());

        report(ownerSession, "/close-board").andExpect(status().isOk())
                .andExpect(jsonPath("$.shops[0].state").value("CLOSED"))
                .andExpect(jsonPath("$.shops[0].lastClose.businessDate").value(DAY1.toString()))
                .andExpect(jsonPath("$.shops[0].lastClose.countedMinor").value(18000))
                .andExpect(jsonPath("$.shops[0].lastClose.expectedMinor").value(19000))
                .andExpect(jsonPath("$.shops[0].lastClose.differenceMinor").value(-1000))
                .andExpect(jsonPath("$.shops[0].lastClose.flagged").value(true))
                .andExpect(jsonPath("$.shops[0].lastClose.note").value("Ten bob missing"))
                .andExpect(jsonPath("$.shops[0].lastClose.closedByName").value("Akinyi"))
                .andExpect(jsonPath("$.shops[0].lastClose.salesTotalMinor").value(19000))
                .andExpect(jsonPath("$.shops[1].state").value("OPEN"))
                .andExpect(jsonPath("$.shops[1].openDate").value(DAY1.toString()))
                .andExpect(jsonPath("$.shops[1].openedByName").value("Akinyi"))
                .andExpect(jsonPath("$.shops[1].openingFloatMinor").value(5000))
                .andExpect(jsonPath("$.shops[1].floatDifferenceMinor").doesNotExist())  // nothing carried on a first day
                .andExpect(jsonPath("$.flaggedCount").value(1))
                .andExpect(jsonPath("$.recentCloses.length()").value(1));

        // the next morning: Limuru never closed yesterday, and Kikuyu opens with less than it counted
        nextDay();
        openDay(cashierSession, 15000).andExpect(status().isCreated());

        report(ownerSession, "/close-board").andExpect(status().isOk())
                .andExpect(jsonPath("$.today").value(DAY1.plusDays(1).toString()))
                .andExpect(jsonPath("$.shops[0].state").value("OPEN"))
                .andExpect(jsonPath("$.shops[0].openingFloatMinor").value(15000))
                .andExpect(jsonPath("$.shops[0].floatDifferenceMinor").value(-3000))
                .andExpect(jsonPath("$.shops[1].state").value("NEEDS_CLOSE"))
                .andExpect(jsonPath("$.shops[1].openDate").value(DAY1.toString()))
                .andExpect(jsonPath("$.needsCloseCount").value(1));
    }

    @Test
    void recentClosesGoBackOnlyAsFarAsAsked() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        closeTheDay();
        today = DAY1.plusDays(10);
        openDay(cashierSession, 0).andExpect(status().isCreated());
        sale(cashierSession, line(soda, "1"), pay("CASH", 5000));
        closeTheDay();

        report(ownerSession, "/close-board?days=5").andExpect(status().isOk())
                .andExpect(jsonPath("$.recentCloses.length()").value(1))
                .andExpect(jsonPath("$.shops[0].state").value("CLOSED"))
                .andExpect(jsonPath("$.shops[0].lastClose.businessDate").value(today.toString()))
                .andExpect(jsonPath("$.flaggedCount").value(0));
        report(ownerSession, "/close-board?days=10").andExpect(status().isOk())
                .andExpect(jsonPath("$.recentCloses.length()").value(2))
                .andExpect(jsonPath("$.recentCloses[0].businessDate").value(today.toString()))   // newest first
                .andExpect(jsonPath("$.recentCloses[1].businessDate").value(DAY1.toString()));

        report(ownerSession, "/close-board?days=0").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DAYS"));
        report(ownerSession, "/close-board?days=91").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DAYS"));
        report(ownerSession, "/close-board?days=90").andExpect(status().isOk());
    }

    // ---------- deni ageing ----------

    /**
     * All sold on day one, then looked at 40 days later:
     *   Mama Rose: 2 sodas (100) due day one, so 40 days overdue; 1 soda (50) due day 36, 2 written off: 30, 5 days overdue
     *   Baba Tom:  2 sodas (100) due day 21, 30 repaid: 70, 20 days overdue
     *   Kamau:     1 soda (50) due day 41, which is today, and 1 kg sugar (190) due day 51; limit 200, so over it
     *   Juma's deni was reversed with its sale, and Wanjiru paid hers in full: neither is owed anything
     */
    private void debtsOfAllAges() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        String rose = deniDue(line(soda, "2"), "Mama Rose", "0711000111", DAY1, pay("DENI", 10000));
        deniDue(line(soda, "1"), "Mama Rose", "0711000111", DAY1.plusDays(35), pay("DENI", 5000));
        String baba = deniDue(line(soda, "2"), "Baba Tom", "0711000222", DAY1.plusDays(20), pay("DENI", 10000));
        String kamau = deniDue(line(soda, "1"), "Kamau", "0711000333", DAY1.plusDays(40), pay("DENI", 5000));
        deniDue(line(sugar, "1"), "Kamau", "0711000333", DAY1.plusDays(50), pay("DENI", 19000));
        String wanjiru = deniDue(line(soda, "1"), "Wanjiru", "0711000444", DAY1.plusDays(7), pay("DENI", 5000));
        deniDue(line(soda, "1"), "Juma", "0711000555", DAY1.plusDays(7), pay("DENI", 5000));

        em.flush();
        String jumaSale = jdbc.queryForObject("""
                select d.sale_id::text from customer_debts d join customers c on c.id = d.customer_id
                 where c.name = 'Juma'""", String.class);
        reverseSale(ownerSession, jumaSale).andExpect(status().isOk());
        repay(cashierSession, baba, "CASH", 3000).andExpect(status().isCreated());
        repay(cashierSession, wanjiru, "TILL", 5000).andExpect(status().isCreated());
        String roseSecondDebt = jdbc.queryForObject("""
                select d.id::text from customer_debts d where d.customer_id = ?::uuid and d.due_date = ?""",
                String.class, rose, DAY1.plusDays(35));
        writeOff(roseSecondDebt, 2000L).andExpect(status().isCreated());
        doPut(ownerSession, businessUrl() + "/customers/" + kamau + "/credit-limit", "{\"creditLimitMinor\":20000}")
                .andExpect(status().isOk());
        em.flush();                                         // each request commits in the app; here they share one transaction

        today = DAY1.plusDays(40);
    }

    @Test
    void deniIsSortedIntoHowLongItIsOverdue() throws Exception {
        debtsOfAllAges();

        report(ownerSession, "/deni-ageing").andExpect(status().isOk())
                .andExpect(jsonPath("$.today").value(today.toString()))
                .andExpect(jsonPath("$.buckets.notDueMinor").value(24000))               // Kamau: due today counts as not yet due
                .andExpect(jsonPath("$.buckets.days1to7Minor").value(3000))              // Rose's second debt
                .andExpect(jsonPath("$.buckets.days8to30Minor").value(7000))             // Baba Tom
                .andExpect(jsonPath("$.buckets.days31PlusMinor").value(10000))           // Rose's first debt
                .andExpect(jsonPath("$.outstandingMinor").value(44000))
                .andExpect(jsonPath("$.overdueMinor").value(20000))
                .andExpect(jsonPath("$.customerCount").value(3))
                .andExpect(jsonPath("$.totalPages").value(1))
                // the longest overdue first; nobody whose deni is settled or cancelled
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].name").value("Mama Rose"))
                .andExpect(jsonPath("$.items[0].phone").value("+254711000111"))
                .andExpect(jsonPath("$.items[0].outstandingMinor").value(13000))
                .andExpect(jsonPath("$.items[0].overdueMinor").value(13000))
                .andExpect(jsonPath("$.items[0].oldestOverdueDays").value(40))
                .andExpect(jsonPath("$.items[0].earliestDueDate").value(DAY1.toString()))
                .andExpect(jsonPath("$.items[0].lastPaymentAt").doesNotExist())
                .andExpect(jsonPath("$.items[1].name").value("Baba Tom"))
                .andExpect(jsonPath("$.items[1].oldestOverdueDays").value(20))
                .andExpect(jsonPath("$.items[1].lastPaymentMinor").value(3000))
                .andExpect(jsonPath("$.items[1].lastPaymentAt").exists())
                .andExpect(jsonPath("$.items[2].name").value("Kamau"))
                .andExpect(jsonPath("$.items[2].outstandingMinor").value(24000))
                .andExpect(jsonPath("$.items[2].overdueMinor").value(0))
                .andExpect(jsonPath("$.items[2].oldestOverdueDays").value(0))
                .andExpect(jsonPath("$.items[2].earliestDueDate").value(DAY1.plusDays(40).toString()))
                .andExpect(jsonPath("$.items[2].creditLimitMinor").value(20000))
                .andExpect(jsonPath("$.items[2].overLimit").value(true));

        // the dashboard's "owed now" is the same money
        dashboard(ownerSession, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.deni.outstandingMinor").value(44000))
                .andExpect(jsonPath("$.deni.overdueMinor").value(20000))
                .andExpect(jsonPath("$.deni.customerCount").value(3));
    }

    @Test
    void deniAgeingComesInPages() throws Exception {
        debtsOfAllAges();

        report(ownerSession, "/deni-ageing?size=1&page=2").andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Kamau"))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.outstandingMinor").value(44000));                 // totals are for everyone
        report(ownerSession, "/deni-ageing?size=1&page=3").andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    // ---------- low stock ----------

    @Test
    void lowStockListsActiveItemsAtOrBelowTheirReorderLevel() throws Exception {
        Shop limuru = secondShop("Limuru");
        inventoryService.update(owner.getId(), limuru.getId(), soda.getId(), new UpdateShopItemRequest(5000L, null, new BigDecimal("20")));
        price(soda, 5000, new BigDecimal("48"));                                         // exactly at the level counts
        price(sugar, 19000, new BigDecimal("10"));                                       // 50 kg: plenty

        Item tea = items.saveAndFlush(new Item(business.getId(), "Tea", Unit.PIECE, null, null));
        price(tea, 2500, new BigDecimal("5"));                                           // none in stock, then archived
        em.flush();
        doPut(ownerSession, businessUrl() + "/items/" + tea.getId(), "{\"name\":\"Tea\",\"active\":false}")
                .andExpect(status().isOk());

        Item salt = items.saveAndFlush(new Item(business.getId(), "Salt", Unit.PIECE, null, null));
        price(salt, 3000, new BigDecimal("5"));                                          // priced but never stocked: not low

        // the neighbour's shelf is empty too, but it is not ours
        Item unga = items.saveAndFlush(new Item(outsiderBusiness.getId(), "Unga", Unit.PIECE, null, null));
        stockService.receive(outsider.getId(), outsiderShop.getId(), unga.getId(),
                new StockInRequest(UUID.randomUUID(), new BigDecimal("1"), null, 10000L, null));
        inventoryService.update(outsider.getId(), outsiderShop.getId(), unga.getId(),
                new UpdateShopItemRequest(12000L, null, new BigDecimal("5")));

        report(ownerSession, "/low-stock").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[0].shopName").value("Kikuyu"))
                .andExpect(jsonPath("$.items[0].itemName").value("Soda"))
                .andExpect(jsonPath("$.items[0].unit").value("PIECE"))
                .andExpect(jsonPath("$.items[0].onHand").value(48))
                .andExpect(jsonPath("$.items[0].reorderLevel").value(48))
                .andExpect(jsonPath("$.items[0].priceMinor").value(5000))
                .andExpect(jsonPath("$.items[0].lastMovementAt").exists())
                .andExpect(jsonPath("$.items[1].shopName").value("Limuru"))
                .andExpect(jsonPath("$.items[1].onHand").value(20));

        report(ownerSession, "/low-stock?shopId=" + limuru.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].shopName").value("Limuru"));
        report(ownerSession, "/low-stock?size=1").andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.totalPages").value(2));
        report(ownerSession, "/low-stock?shopId=" + outsiderShop.getId()).andExpect(status().isForbidden());

        // a shop that is closed down drops off the list
        jdbc.update("update shops set status = 'INACTIVE' where id = ?", limuru.getId());
        report(ownerSession, "/low-stock").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // ---------- who may look ----------

    @Test
    void onlyTheBusinessOwnerSeesTheBoards() throws Exception {
        for (String board : new String[]{"/close-board", "/deni-ageing", "/low-stock"}) {
            report(cashierSession, board).andExpect(status().isForbidden());
            report(null, board).andExpect(status().isUnauthorized());
            report(loginAs(OUTSIDER, PW), board).andExpect(status().isForbidden());
        }
    }
}

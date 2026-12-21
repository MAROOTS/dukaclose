package com.dukaclose.api.deni;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.support.AbstractReportsApiTest;
import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Taking back a deni repayment entered by mistake. Until this suite existed, every reversal failed with a database
 * error: the day and the shop were handed to the reversal in each other's places.
 */
class RepaymentReversalApiTest extends AbstractReportsApiTest {

    private String saleId, paymentId;

    /** Mama Rose takes 2 sodas (KSh 100) on deni, then repays KSh 40 in cash. */
    @BeforeEach
    void roseRepaysPartOfHerDeni() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        String json = deniSale(cashierSession, line(soda, "2"), "Mama Rose", "0711000111", pay("DENI", 10000));
        saleId = JsonPath.read(json, "$.id");
        roseId = JsonPath.read(json, "$.deni.customerId");
        paymentId = read(repay(cashierSession, roseId, "CASH", 4000).andExpect(status().isCreated()), "$.id");
    }

    private String ledgerUrl() {
        return shopUrl() + "/customers/" + roseId + "/ledger";
    }

    @Test
    void theOwnerTakesBackARepaymentAndTheDeniIsOwedAgain() throws Exception {
        doGet(ownerSession, ledgerUrl()).andExpect(jsonPath("$.customer.outstandingMinor").value(6000));
        reverseSale(ownerSession, saleId).andExpect(status().isConflict())               // paid against: not yet
                .andExpect(jsonPath("$.code").value("DEBT_HAS_PAYMENTS"));

        reversePayment(paymentId).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(paymentId))
                .andExpect(jsonPath("$.reversal.reason").value("Entered twice"))
                .andExpect(jsonPath("$.reversal.reversedByName").value("Akinyi"));

        // stored against today's day in this shop
        em.flush();
        Map<String, Object> row = jdbc.queryForMap("select shop_id, shop_day_id from debt_payment_reversals where payment_id = ?",
                UUID.fromString(paymentId));
        assertThat(row.get("shop_id")).isEqualTo(shop.getId());
        assertThat(row.get("shop_day_id")).isEqualTo(jdbc.queryForObject(
                "select id from shop_days where shop_id = ? and status = 'OPEN'", UUID.class, shop.getId()));

        doGet(ownerSession, ledgerUrl()).andExpect(jsonPath("$.customer.outstandingMinor").value(10000));
        preview(ownerSession).andExpect(jsonPath("$.collections.cashMinor").value(0))
                .andExpect(jsonPath("$.collections.reversedCount").value(1))
                .andExpect(jsonPath("$.drawer.cashCollectionsMinor").value(0))
                .andExpect(jsonPath("$.drawer.expectedMinor").value(0));

        // nothing has been paid against the sale any more, so it can be reversed now
        reverseSale(ownerSession, saleId).andExpect(status().isOk());
    }

    @Test
    void aCashierTakesBackOnlyTheirOwnRepayments() throws Exception {
        String ownersPayment = read(repay(ownerSession, roseId, "POCHI", 1000).andExpect(status().isCreated()), "$.id");

        doPost(cashierSession, shopUrl() + "/debt-payments/" + ownersPayment + "/reverse", "{\"reason\":\"Wrong customer\"}")
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_YOUR_ENTRY"));
        doPost(cashierSession, shopUrl() + "/debt-payments/" + paymentId + "/reverse", "{\"reason\":\"Wrong customer\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.reversal.reversedByName").value("Otieno"));
    }

    @Test
    void aRepaymentIsTakenBackOnceAndOnlyOnItsOwnDay() throws Exception {
        doPost(ownerSession, shopUrl() + "/debt-payments/" + paymentId + "/reverse", "{\"reason\":\"no\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REASON_REQUIRED"));
        reversePayment(paymentId).andExpect(status().isOk());
        reversePayment(paymentId).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_REVERSED"));

        String yesterdays = read(repay(cashierSession, roseId, "CASH", 2000).andExpect(status().isCreated()), "$.id");
        closeTheDay();
        nextDay();
        openDay(cashierSession, 2000).andExpect(status().isCreated());
        reversePayment(yesterdays).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DAY_CLOSED"));
    }

    @Test
    void nobodyElsesRepaymentCanBeTakenBack() throws Exception {
        reversePayment(UUID.randomUUID().toString()).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_FOUND"));
        doPost(loginAs(OUTSIDER, PW), shopUrl() + "/debt-payments/" + paymentId + "/reverse", "{\"reason\":\"Mine now\"}")
                .andExpect(status().isForbidden());
        em.flush();
        assertThat(jdbc.queryForObject("select count(*) from debt_payment_reversals", Long.class)).isZero();
    }
}

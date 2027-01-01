package com.dukaclose.api.concurrency;

import static org.assertj.core.api.Assertions.assertThat;

import com.dukaclose.api.day.BusinessClock;
import com.dukaclose.api.deni.*;
import com.dukaclose.api.inventory.Unit;
import com.dukaclose.api.sales.CreateSaleRequest;
import com.dukaclose.api.sales.PaymentMethod;
import com.dukaclose.api.sales.SaleReversalService;
import com.dukaclose.api.sales.SaleService;
import com.dukaclose.api.support.AbstractConcurrencyTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DeniConcurrencyTest extends AbstractConcurrencyTest {

    @Autowired DebtPaymentService payments;
    @Autowired DebtWriteOffService writeOffs;
    @Autowired SaleReversalService reversals;
    @Autowired CustomerDebtRepository debtRepo;
    @Autowired DebtService debtService;

    /** One kilo of sugar at KSh 190: KSh 90 cash and KSh 100 on deni to a customer with this phone number. */
    private SaleService.SaleResult deniSale(World w, String phone) {
        CreateSaleRequest request = new CreateSaleRequest(
                List.of(new CreateSaleRequest.LineRequest(w.itemId(), BigDecimal.ONE, null)),
                List.of(new CreateSaleRequest.AllocationRequest(PaymentMethod.CASH, 9000L),
                        new CreateSaleRequest.AllocationRequest(PaymentMethod.DENI, 10000L)),
                new CreateSaleRequest.CustomerRequest("Customer " + phone.substring(7), phone),
                LocalDate.now(BusinessClock.ZONE).plusDays(14));
        return saleService.create(w.cashierId(), w.shopId(), UUID.randomUUID(), request);
    }

    private RepayRequest repay(UUID customerId, long amount) {
        return new RepayRequest(customerId, CollectionMethod.CASH, amount, null);
    }

    private long owed(UUID customerId) {
        return debtService.outstanding(List.of(customerId)).getOrDefault(customerId, 0L);
    }

    // ---------- repayments ----------

    @Test
    void repaymentsAtTheSameTimeCanNeverPayMoreThanIsOwed() throws Exception {
        World w = world(Unit.KG, "20", 240000, 19000, true);
        UUID customerId = deniSale(w, "0712000001").sale().deni().customerId();      // owes KSh 100
        List<Callable<DebtPaymentService.Result>> tasks = new ArrayList<>();
        for (int i = 0; i < 5; i++) {                                                // five KSh 30 payments at once
            tasks.add(() -> payments.pay(w.cashierId(), w.shopId(), UUID.randomUUID(), repay(customerId, 3000)));
        }

        List<Outcome<DebtPaymentService.Result>> out = race(tasks);

        assertThat(codes(out)).isSubsetOf("OK", "OVERPAYMENT");
        assertThat(countCode(out, "OK")).isEqualTo(3);                               // KSh 90 fits, a fourth does not
        assertThat(countCode(out, "OVERPAYMENT")).isEqualTo(2);
        assertThat(owed(customerId)).isEqualTo(1000);
        assertThat(rows("select count(*) from debt_payments")).isEqualTo(3);
    }

    @Test
    void aDoubleTappedRepaymentIsCollectedOnce() throws Exception {
        World w = world(Unit.KG, "20", 240000, 19000, true);
        UUID customerId = deniSale(w, "0712000002").sale().deni().customerId();
        UUID key = UUID.randomUUID();
        List<Callable<DebtPaymentService.Result>> tasks = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            tasks.add(() -> payments.pay(w.cashierId(), w.shopId(), key, repay(customerId, 3000)));
        }

        List<Outcome<DebtPaymentService.Result>> out = race(tasks);

        assertThat(codes(out)).allMatch("OK"::equals);
        assertThat(out.stream().map(o -> o.value().payment().id()).distinct().count()).isEqualTo(1);
        assertThat(out.stream().filter(o -> !o.value().replayed()).count()).isEqualTo(1);
        assertThat(owed(customerId)).isEqualTo(7000);
    }

    // ---------- write-offs ----------

    @Test
    void writeOffsAtTheSameTimeCanNeverExceedTheDebt() throws Exception {
        World w = world(Unit.KG, "20", 240000, 19000, true);
        SaleService.SaleResult sale = deniSale(w, "0712000003");
        UUID debtId = debtRepo.findBySaleId(sale.sale().id()).orElseThrow().getId();
        List<Callable<DebtViews.WriteOffResponse>> tasks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            tasks.add(() -> writeOffs.writeOff(w.ownerId(), w.businessId(), debtId, new WriteOffRequest(3000L, "Hardship")));
        }

        List<Outcome<DebtViews.WriteOffResponse>> out = race(tasks);

        assertThat(codes(out)).isSubsetOf("OK", "WRITE_OFF_TOO_LARGE");
        assertThat(countCode(out, "OK")).isEqualTo(3);
        assertThat(rows("select coalesce(sum(amount_minor), 0) from debt_write_offs")).isEqualTo(9000);
        assertThat(owed(sale.sale().deni().customerId())).isEqualTo(1000);
    }

    @Test
    void aWriteOffRacingARepaymentSettlesAtMostTheWholeDebt() throws Exception {
        World w = world(Unit.KG, "20", 240000, 19000, true);
        SaleService.SaleResult sale = deniSale(w, "0712000004");
        UUID customerId = sale.sale().deni().customerId();
        UUID debtId = debtRepo.findBySaleId(sale.sale().id()).orElseThrow().getId();
        List<Callable<Object>> tasks = new ArrayList<>();
        tasks.add(() -> payments.pay(w.cashierId(), w.shopId(), UUID.randomUUID(), repay(customerId, 6000)));
        tasks.add(() -> writeOffs.writeOff(w.ownerId(), w.businessId(), debtId, new WriteOffRequest(6000L, "Hardship")));

        List<Outcome<Object>> out = race(tasks);

        assertThat(countCode(out, "OK")).as("KSh 60 and KSh 60 do not both fit in KSh 100").isEqualTo(1);
        assertThat(codes(out)).isSubsetOf("OK", "OVERPAYMENT", "WRITE_OFF_TOO_LARGE");
        assertThat(owed(customerId)).isEqualTo(4000);
    }

    // ---------- reversing a sale ----------

    @Test
    void twoPeopleReversingTheSameSaleReverseItOnce() throws Exception {
        World w = world(Unit.PIECE, "50", 100000, 5000, true);
        UUID saleId = saleService.create(w.cashierId(), w.shopId(), UUID.randomUUID(), cashSale(w, "3", 15000)).sale().id();
        assertThat(onHand(w)).isEqualByComparingTo("47");
        List<Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            tasks.add(() -> reversals.reverse(w.ownerId(), w.shopId(), saleId, "Wrong item"));
        }

        List<Outcome<Object>> out = race(tasks);

        assertThat(codes(out)).isSubsetOf("OK", "ALREADY_REVERSED");
        assertThat(countCode(out, "OK")).isEqualTo(1);
        assertThat(onHand(w)).isEqualByComparingTo("50");              // the three sodas came back once, not six times
        assertThat(rows("select count(*) from sale_reversals")).isEqualTo(1);
        assertThat(stockService.findMismatches(w.shopId())).isEmpty();
    }

    @Test
    void reversingADeniSaleWhileTheCustomerPaysNeverLeavesBoth() throws Exception {
        World w = world(Unit.KG, "20", 240000, 19000, true);
        int reversedFirst = 0;
        int paidFirst = 0;

        for (int round = 0; round < 6; round++) {
            SaleService.SaleResult sale = deniSale(w, "07120001" + String.format("%02d", round));
            UUID saleId = sale.sale().id();
            UUID customerId = sale.sale().deni().customerId();
            UUID debtId = debtRepo.findBySaleId(saleId).orElseThrow().getId();

            List<Callable<Object>> tasks = new ArrayList<>();
            tasks.add(() -> reversals.reverse(w.ownerId(), w.shopId(), saleId, "Wrong customer"));
            tasks.add(() -> payments.pay(w.cashierId(), w.shopId(), UUID.randomUUID(), repay(customerId, 5000)));
            List<Outcome<Object>> out = race(tasks);
            Outcome<Object> reversal = out.get(0);
            Outcome<Object> payment = out.get(1);
            String label = "round " + (round + 1);

            String debtStatus = jdbc.queryForObject("select status from customer_debts where id = ?", String.class, debtId);
            String saleStatus = jdbc.queryForObject("select status from sales where id = ?", String.class, saleId);
            long paymentRows = rows("select count(*) from debt_payments where customer_id = ?", customerId);

            if (reversal.ok()) {
                reversedFirst++;
                assertThat(payment.code()).as(label).isEqualTo("OVERPAYMENT");       // nothing left to pay
                assertThat(debtStatus).as(label).isEqualTo("VOID");
                assertThat(saleStatus).as(label).isEqualTo("REVERSED");
                assertThat(paymentRows).as(label).isZero();
            } else {
                paidFirst++;
                assertThat(reversal.code()).as(label).isEqualTo("DEBT_HAS_PAYMENTS");
                assertThat(payment.ok()).as(label).isTrue();
                assertThat(debtStatus).as(label).isEqualTo("ACTIVE");
                assertThat(saleStatus).as(label).isEqualTo("COMPLETED");
                assertThat(paymentRows).as(label).isEqualTo(1);
            }
        }

        assertThat(reversedFirst + paidFirst).isEqualTo(6);
        assertThat(stockService.findMismatches(w.shopId())).isEmpty();
    }
}

package com.dukaclose.api.concurrency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

import com.dukaclose.api.day.BusinessClock;
import com.dukaclose.api.deni.DebtService;
import com.dukaclose.api.inventory.Unit;
import com.dukaclose.api.sales.CreateSaleRequest;
import com.dukaclose.api.sales.PaymentMethod;
import com.dukaclose.api.sales.SaleService;
import com.dukaclose.api.support.AbstractConcurrencyTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * A sale writes its receipt number, the sale, its lines, the stock it takes, how it was paid, and any deni, in one
 * transaction. When the very last of those writes fails, everything before it must be gone too: no sale without
 * its deni, no stock taken for a sale that does not exist, and no receipt number lost.
 *
 * The failure is real: the deni write is made to throw, after every other write has already gone to the database.
 * Nothing here runs in a rolled-back test transaction, so what is checked is what was actually committed.
 */
class SaleAtomicityTest extends AbstractConcurrencyTest {

    @MockitoSpyBean DebtService debts;

    private void deniWriteFails() {
        doThrow(new IllegalStateException("Disk full")).when(debts)
                .create(any(), any(), any(), any(), anyLong(), any());
    }

    private CreateSaleRequest deniSale(World w, String phone) {
        return new CreateSaleRequest(
                List.of(new CreateSaleRequest.LineRequest(w.itemId(), BigDecimal.ONE, null)),
                List.of(new CreateSaleRequest.AllocationRequest(PaymentMethod.DENI, 5000L)),
                new CreateSaleRequest.CustomerRequest("Mama Rose", phone), LocalDate.now(BusinessClock.ZONE).plusDays(7));
    }

    private long count(String table, World w) {
        return rows("select count(*) from " + table + " where shop_id = ?", w.shopId());
    }

    @Test
    void aSaleThatFailsAtItsLastWriteLeavesNothingBehind() {
        World w = world(Unit.PIECE, "10", 20000, 5000, true);
        deniWriteFails();
        UUID key = UUID.randomUUID();

        assertThatThrownBy(() -> saleService.create(w.cashierId(), w.shopId(), key, deniSale(w, "+254711000111")))
                .hasMessage("Disk full");

        assertThat(count("sales", w)).isZero();
        assertThat(count("sale_lines", w)).isZero();
        assertThat(count("sale_allocations", w)).isZero();
        assertThat(rows("select count(*) from stock_movements where shop_id = ? and movement_type = 'SALE'", w.shopId()))
                .as("no stock taken").isZero();
        assertThat(onHand(w)).isEqualByComparingTo("10");
        assertThat(rows("select count(*) from customers where business_id = ?", w.businessId()))
                .as("the customer it made on the way is gone too").isZero();
        assertThat(rows("select count(*) from customer_debts where business_id = ?", w.businessId())).isZero();
        assertThat(rows("select last_receipt_no from shop_counters where shop_id = ?", w.shopId()))
                .as("the receipt number it took is given back").isZero();
        assertThat(stockService.findMismatches(w.shopId())).isEmpty();

        // the cashier tries again with the same key once the fault has cleared: a new sale, receipt 1
        reset(debts);
        SaleService.SaleResult retry = saleService.create(w.cashierId(), w.shopId(), key, deniSale(w, "+254711000111"));
        assertThat(retry.replayed()).isFalse();
        assertThat(retry.sale().receiptNo()).isEqualTo(1);
        assertThat(retry.sale().deni().amountMinor()).isEqualTo(5000);
        assertThat(onHand(w)).isEqualByComparingTo("9");
        assertThat(count("sales", w)).isEqualTo(1);
    }

    @Test
    void failedSalesRacingGoodOnesLeaveNoGapsInTheReceipts() throws Exception {
        World w = world(Unit.PIECE, "100", 200000, 5000, true);
        deniWriteFails();

        List<Callable<SaleService.SaleResult>> tasks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String phone = "+2547110002" + String.format("%02d", i);
            tasks.add(() -> saleService.create(w.cashierId(), w.shopId(), UUID.randomUUID(), deniSale(w, phone)));
            tasks.add(() -> saleService.create(w.cashierId(), w.shopId(), UUID.randomUUID(), cashSale(w, "1", 5000)));
        }
        List<Outcome<SaleService.SaleResult>> out = race(tasks);

        assertThat(out.stream().filter(Outcome::ok).count()).as(codes(out).toString()).isEqualTo(6);
        assertThat(out.stream().filter(o -> !o.ok()).map(o -> o.error().getMessage())).containsOnly("Disk full");

        List<Long> receipts = jdbc.queryForList("select receipt_no from sales where shop_id = ? order by receipt_no",
                Long.class, w.shopId());
        assertThat(receipts).containsExactly(1L, 2L, 3L, 4L, 5L, 6L);
        assertThat(rows("select last_receipt_no from shop_counters where shop_id = ?", w.shopId())).isEqualTo(6);
        assertThat(onHand(w)).isEqualByComparingTo("94");
        assertThat(count("sale_lines", w)).isEqualTo(6);
        assertThat(rows("select count(*) from sale_allocations where shop_id = ? and method = 'DENI'", w.shopId())).isZero();
        assertThat(rows("select count(*) from customers where business_id = ?", w.businessId())).isZero();
        assertThat(stockService.findMismatches(w.shopId())).isEmpty();
    }
}

package com.dukaclose.api.concurrency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.dukaclose.api.closing.CashCountRequest;
import com.dukaclose.api.closing.CashCountService;
import com.dukaclose.api.closing.CloseRequest;
import com.dukaclose.api.closing.CloseService;
import com.dukaclose.api.day.BusinessClock;
import com.dukaclose.api.day.OpenDayRequest;
import com.dukaclose.api.inventory.Unit;
import com.dukaclose.api.refunds.*;
import com.dukaclose.api.sales.SaleLineRepository;
import com.dukaclose.api.support.AbstractConcurrencyTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class RefundConcurrencyTest extends AbstractConcurrencyTest {

    static final LocalDate DAY1 = LocalDate.of(2026, 11, 2);
    static final LocalDate DAY2 = LocalDate.of(2026, 11, 3);

    @MockitoBean BusinessClock clock;

    @Autowired RefundService refunds;
    @Autowired CashCountService counts;
    @Autowired CloseService closes;
    @Autowired SaleLineRepository saleLines;

    @BeforeEach
    void startOnDayOne() {
        when(clock.today()).thenReturn(DAY1);
    }

    private record Setup(World world, UUID saleId, UUID lineId) {}

    /** Day one: 2 kg of sugar sold for cash and the day closed. Day two: opened, where refunds are recorded. */
    private Setup soldYesterday() {
        World w = world(Unit.KG, "75", 900000, 19000, true);
        UUID saleId = saleService.create(w.cashierId(), w.shopId(), UUID.randomUUID(), cashSale(w, "2", 38000)).sale().id();
        UUID lineId = saleLines.findBySaleIdOrderByLineNo(saleId).get(0).getId();

        UUID countId = counts.record(w.ownerId(), w.shopId(), UUID.randomUUID(), new CashCountRequest(38000L)).count().id();
        closes.close(w.ownerId(), w.shopId(), UUID.randomUUID(), new CloseRequest(countId, null));

        when(clock.today()).thenReturn(DAY2);
        dayService.open(w.ownerId(), w.shopId(), new OpenDayRequest(38000L));
        return new Setup(w, saleId, lineId);
    }

    private RefundRequest kilo(UUID lineId, String quantity, long payout) {
        return new RefundRequest(
                List.of(new RefundRequest.LineRequest(lineId, new BigDecimal(quantity), Disposition.RESTOCK)),
                List.of(new RefundRequest.PayoutRequest(PayoutMethod.CASH, payout)),
                "Customer returned it");
    }

    @Test
    void refundsAtTheSameTimeCanNeverReturnMoreThanWasSold() throws Exception {
        Setup s = soldYesterday();                                  // 2 kg were sold
        List<Callable<RefundService.Result>> tasks = new ArrayList<>();
        for (int i = 0; i < 3; i++) {                               // three people each bring back 1 kg
            tasks.add(() -> refunds.create(s.world().ownerId(), s.world().shopId(), s.saleId(), UUID.randomUUID(),
                    kilo(s.lineId(), "1", 19000)));
        }

        List<Outcome<RefundService.Result>> out = race(tasks);

        assertThat(codes(out)).isSubsetOf("OK", "REFUND_EXCEEDS_SOLD");
        assertThat(countCode(out, "OK")).isEqualTo(2);
        assertThat(countCode(out, "REFUND_EXCEEDS_SOLD")).isEqualTo(1);
        assertThat(rows("select coalesce(sum(quantity), 0)::bigint from sale_refund_lines")).isEqualTo(2);
        assertThat(rows("select coalesce(sum(total_minor), 0) from sale_refunds")).isEqualTo(38000);
        assertThat(onHand(s.world())).isEqualByComparingTo("75");   // 75 - 2 sold + 2 returned
        assertThat(stockService.findMismatches(s.world().shopId())).isEmpty();
    }

    @Test
    void twoFullRefundsOfTheSameSaleAtOnceRefundItOnce() throws Exception {
        Setup s = soldYesterday();
        List<Callable<RefundService.Result>> tasks = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            tasks.add(() -> refunds.create(s.world().ownerId(), s.world().shopId(), s.saleId(), UUID.randomUUID(),
                    kilo(s.lineId(), "2", 38000)));
        }

        List<Outcome<RefundService.Result>> out = race(tasks);

        assertThat(countCode(out, "OK")).isEqualTo(1);
        assertThat(countCode(out, "REFUND_EXCEEDS_SOLD")).isEqualTo(1);
        assertThat(rows("select count(*) from sale_refunds")).isEqualTo(1);
        assertThat(onHand(s.world())).isEqualByComparingTo("75");
    }

    @Test
    void aDoubleTappedRefundIsRefundedOnce() throws Exception {
        Setup s = soldYesterday();
        UUID key = UUID.randomUUID();
        List<Callable<RefundService.Result>> tasks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            tasks.add(() -> refunds.create(s.world().ownerId(), s.world().shopId(), s.saleId(), key,
                    kilo(s.lineId(), "1", 19000)));
        }

        List<Outcome<RefundService.Result>> out = race(tasks);

        assertThat(codes(out)).allMatch("OK"::equals);
        assertThat(out.stream().map(o -> o.value().refund().id()).distinct().count()).isEqualTo(1);
        assertThat(out.stream().filter(o -> !o.value().replayed()).count()).isEqualTo(1);
        assertThat(onHand(s.world())).isEqualByComparingTo("74");    // one kilo back on the shelf, not four
        assertThat(rows("select count(*) from sale_refunds")).isEqualTo(1);
        assertThat(stockService.findMismatches(s.world().shopId())).isEmpty();
    }
}

package com.dukaclose.api.concurrency;

import static org.assertj.core.api.Assertions.assertThat;

import com.dukaclose.api.closing.*;
import com.dukaclose.api.day.DayStatus;
import com.dukaclose.api.day.ShopDayRepository;
import com.dukaclose.api.inventory.StockInRequest;
import com.dukaclose.api.inventory.Unit;
import com.dukaclose.api.money.*;
import com.dukaclose.api.support.AbstractConcurrencyTest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class CloseConcurrencyTest extends AbstractConcurrencyTest {

    @Autowired CashCountService counts;
    @Autowired CloseService closes;
    @Autowired MoneyService money;
    @Autowired ShopDayRepository days;
    @Autowired PlatformTransactionManager txManager;

    private UUID countOnEmptyDrawer(World w) {
        return counts.record(w.ownerId(), w.shopId(), UUID.randomUUID(), new CashCountRequest(0L)).count().id();
    }

    // ---------- a sale racing the close ----------

    @Test
    void aSaleRacingTheCloseNeverSlipsIntoAClosedDayUnseen() throws Exception {
        int closedFirst = 0;
        int saleFirst = 0;

        for (int round = 0; round < 6; round++) {
            World w = world(Unit.PIECE, "50", 100000, 5000, true);
            UUID countId = countOnEmptyDrawer(w);                       // the drawer was counted before anything sold

            List<Callable<Object>> tasks = new ArrayList<>();
            tasks.add(() -> closes.close(w.ownerId(), w.shopId(), UUID.randomUUID(), new CloseRequest(countId, null)));
            for (int i = 0; i < 6; i++) {
                tasks.add(() -> saleService.create(w.cashierId(), w.shopId(), UUID.randomUUID(), cashSale(w, "1", 5000)));
            }
            for (int i = 0; i < 2; i++) {                               // deliveries too: they lock the day as well
                tasks.add(() -> stockService.receive(w.ownerId(), w.shopId(), w.itemId(),
                        new StockInRequest(UUID.randomUUID(), BigDecimal.ONE, null, 2000L, null)));
            }

            List<Outcome<Object>> out = race(tasks);
            Outcome<Object> close = out.get(0);
            List<Outcome<Object>> sales = out.subList(1, 7);
            List<Outcome<Object>> deliveries = out.subList(7, 9);

            long saleRows = rows("select count(*) from sales where shop_id = ?", w.shopId());
            String status = jdbc.queryForObject("select status from shop_days where shop_id = ?", String.class, w.shopId());
            String label = "round " + (round + 1);

            assertThat(deliveries.stream().map(Outcome::code)).as(label).allMatch("OK"::equals);
            assertThat(sales.stream().filter(Outcome::ok).count()).as(label + ": every sale that said yes exists")
                    .isEqualTo(saleRows);

            if (close.ok()) {
                // The close got in first. The drawer had been counted at zero, so no sale can have beaten it
                // (that would have made the count stale). Every sale must therefore have been refused.
                closedFirst++;
                assertThat(status).as(label).isEqualTo("CLOSED");
                assertThat(saleRows).as(label).isZero();
                assertThat(codes(sales)).as(label).allMatch("NO_OPEN_DAY"::equals);
                assertThat(rows("select count(*) from day_closes where shop_id = ?", w.shopId())).as(label).isEqualTo(1);
                assertThat(jdbc.queryForObject("select (snapshot->'sales'->>'count')::bigint from day_closes "
                        + "where shop_id = ?", Long.class, w.shopId())).as(label + ": the snapshot saw every sale").isEqualTo(saleRows);
            } else {
                // A sale got in first, so the count was out of date and the close was refused. The day stays open.
                saleFirst++;
                assertThat(close.code()).as(label).isEqualTo("COUNT_STALE");
                assertThat(status).as(label).isEqualTo("OPEN");
                assertThat(saleRows).as(label).isGreaterThan(0);
                assertThat(codes(sales)).as(label).allMatch("OK"::equals);
                assertThat(rows("select count(*) from day_closes where shop_id = ?", w.shopId())).as(label).isZero();
            }
            assertThat(stockService.findMismatches(w.shopId())).as(label).isEmpty();
        }
        assertThat(closedFirst + saleFirst).isEqualTo(6);
    }

    @Test
    void theCloseWaitsForWorkThatIsAlreadyInFlight() throws Exception {
        World w = world(Unit.PIECE, "50", 100000, 5000, true);
        UUID countId = countOnEmptyDrawer(w);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch holding = new CountDownLatch(1);
            CountDownLatch release = new CountDownLatch(1);
            TransactionTemplate tx = new TransactionTemplate(txManager);

            // Stands in for a sale that has started: it holds the shared lock on the day until we let go
            Future<?> inFlight = pool.submit(() -> tx.executeWithoutResult(status -> {
                days.findLockedForShare(w.shopId(), DayStatus.OPEN).orElseThrow();
                holding.countDown();
                try {
                    release.await(30, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
            assertThat(holding.await(10, TimeUnit.SECONDS)).isTrue();

            Future<CloseService.Result> closing = pool.submit(
                    () -> closes.close(w.ownerId(), w.shopId(), UUID.randomUUID(), new CloseRequest(countId, null)));
            Thread.sleep(800);
            assertThat(closing.isDone()).as("the close must wait for the work in flight").isFalse();

            release.countDown();
            inFlight.get(10, TimeUnit.SECONDS);
            CloseService.Result result = closing.get(30, TimeUnit.SECONDS);

            assertThat(result.replayed()).isFalse();
            assertThat(rows("select count(*) from day_closes")).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    // ---------- closing twice ----------

    @Test
    void twoClosesWithDifferentKeysCloseTheDayOnce() throws Exception {
        World w = world(Unit.PIECE, "50", 100000, 5000, true);
        UUID countId = countOnEmptyDrawer(w);
        List<Callable<CloseService.Result>> tasks = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            tasks.add(() -> closes.close(w.ownerId(), w.shopId(), UUID.randomUUID(), new CloseRequest(countId, null)));
        }

        List<Outcome<CloseService.Result>> out = race(tasks);

        assertThat(countCode(out, "OK")).isEqualTo(1);
        assertThat(countCode(out, "NO_OPEN_DAY")).isEqualTo(1);
        assertThat(rows("select count(*) from day_closes")).isEqualTo(1);
    }

    @Test
    void aDoubleTappedCloseIsOneCloseAndEveryTapGetsTheSameAnswer() throws Exception {
        World w = world(Unit.PIECE, "50", 100000, 5000, true);
        UUID countId = countOnEmptyDrawer(w);
        UUID key = UUID.randomUUID();
        List<Callable<CloseService.Result>> tasks = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            tasks.add(() -> closes.close(w.ownerId(), w.shopId(), key, new CloseRequest(countId, null)));
        }

        List<Outcome<CloseService.Result>> out = race(tasks);

        assertThat(codes(out)).allMatch("OK"::equals);
        assertThat(out.stream().map(o -> o.value().close().id()).distinct().count()).isEqualTo(1);
        assertThat(out.stream().filter(o -> !o.value().replayed()).count()).isEqualTo(1);
        assertThat(rows("select count(*) from day_closes")).isEqualTo(1);
    }

    // ---------- double taps on the things that guard the drawer ----------

    @Test
    void aDoubleTappedCashCountIsOneCount() throws Exception {
        World w = world(Unit.PIECE, "50", 100000, 5000, true);
        UUID key = UUID.randomUUID();
        List<Callable<CashCountService.Result>> tasks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            tasks.add(() -> counts.record(w.cashierId(), w.shopId(), key, new CashCountRequest(0L)));
        }

        List<Outcome<CashCountService.Result>> out = race(tasks);

        assertThat(codes(out)).allMatch("OK"::equals);
        assertThat(out.stream().map(o -> o.value().count().id()).distinct().count()).isEqualTo(1);
        assertThat(out.stream().filter(o -> !o.value().replayed()).count()).isEqualTo(1);
        assertThat(rows("select count(*) from cash_counts")).isEqualTo(1);
    }

    @Test
    void aDoubleTappedMoneyEntryIsOneEntry() throws Exception {
        World w = world(Unit.PIECE, "50", 100000, 5000, true);
        UUID key = UUID.randomUUID();
        List<Callable<MoneyService.Result>> tasks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            tasks.add(() -> money.create(w.cashierId(), w.shopId(), key,
                    new MoneyRequest(MoneyCategory.TRANSPORT, MoneyMethod.CASH, 3000L, "Matatu to town")));
        }

        List<Outcome<MoneyService.Result>> out = race(tasks);

        assertThat(codes(out)).allMatch("OK"::equals);
        assertThat(out.stream().map(o -> o.value().movement().id()).distinct().count()).isEqualTo(1);
        assertThat(out.stream().filter(o -> !o.value().replayed()).count()).isEqualTo(1);
        assertThat(rows("select count(*) from money_movements")).isEqualTo(1);
    }

    // ---------- opening the day ----------

    @Test
    void twoPeopleOpeningTheSameDayAtOnceOpenItOnce() throws Exception {
        World w = world(Unit.PIECE, "50", 100000, 5000, false);
        List<Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            tasks.add(() -> dayService.open(w.cashierId(), w.shopId(), new com.dukaclose.api.day.OpenDayRequest(0L)));
        }

        List<Outcome<Object>> out = race(tasks);

        assertThat(codes(out)).isSubsetOf("OK", "DAY_ALREADY_OPEN");
        assertThat(countCode(out, "OK")).isEqualTo(1);
        assertThat(countCode(out, "DAY_ALREADY_OPEN")).isEqualTo(4);
        assertThat(rows("select count(*) from shop_days")).isEqualTo(1);
    }
}

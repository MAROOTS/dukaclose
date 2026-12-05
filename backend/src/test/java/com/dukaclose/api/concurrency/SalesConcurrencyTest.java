package com.dukaclose.api.concurrency;

import static org.assertj.core.api.Assertions.assertThat;

import com.dukaclose.api.inventory.*;
import com.dukaclose.api.sales.SaleService;
import com.dukaclose.api.support.AbstractConcurrencyTest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class SalesConcurrencyTest extends AbstractConcurrencyTest {

    @Test
    void theLastUnitsOfStockAreSoldExactlyOnce() throws Exception {
        World w = world(Unit.PIECE, "5", 10000, 5000, true);          // five sodas on the shelf
        List<Callable<SaleService.SaleResult>> tasks = new ArrayList<>();
        for (int i = 0; i < 12; i++) {                                // twelve customers want one each, all at once
            tasks.add(() -> saleService.create(w.cashierId(), w.shopId(), UUID.randomUUID(), cashSale(w, "1", 5000)));
        }

        List<Outcome<SaleService.SaleResult>> out = race(tasks);

        assertThat(codes(out)).isSubsetOf("OK", "INSUFFICIENT_STOCK");
        assertThat(countCode(out, "OK")).isEqualTo(5);
        assertThat(countCode(out, "INSUFFICIENT_STOCK")).isEqualTo(7);
        assertThat(onHand(w)).isEqualByComparingTo("0");               // never negative, never oversold
        assertThat(jdbc.queryForList("select receipt_no from sales order by receipt_no", Long.class))
                .containsExactly(1L, 2L, 3L, 4L, 5L);                  // no number skipped, none used twice
        assertThat(stockService.findMismatches(w.shopId())).isEmpty();
    }

    @Test
    void manySalesOfTheSameItemNeverLoseAnUpdate() throws Exception {
        World w = world(Unit.PIECE, "100", 200000, 5000, true);
        List<Callable<SaleService.SaleResult>> tasks = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            tasks.add(() -> saleService.create(w.cashierId(), w.shopId(), UUID.randomUUID(), cashSale(w, "1", 5000)));
        }

        List<Outcome<SaleService.SaleResult>> out = race(tasks);

        assertThat(codes(out)).allMatch("OK"::equals);
        assertThat(onHand(w)).isEqualByComparingTo("80");              // exactly twenty left the shelf
        assertThat(rows("select coalesce(sum(total_minor), 0) from sales")).isEqualTo(20 * 5000);
        List<Long> expected = LongStream.rangeClosed(1, 20).boxed().toList();
        assertThat(jdbc.queryForList("select receipt_no from sales order by receipt_no", Long.class))
                .containsExactlyElementsOf(expected);
        assertThat(stockService.findMismatches(w.shopId())).isEmpty();
    }

    @Test
    void aDoubleTappedSaleIsRecordedOnceAndEveryTapGetsTheSameReceipt() throws Exception {
        World w = world(Unit.PIECE, "50", 100000, 5000, true);
        UUID key = UUID.randomUUID();
        List<Callable<SaleService.SaleResult>> tasks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            tasks.add(() -> saleService.create(w.cashierId(), w.shopId(), key, cashSale(w, "1", 5000)));
        }

        List<Outcome<SaleService.SaleResult>> out = race(tasks);

        assertThat(codes(out)).allMatch("OK"::equals);
        assertThat(out.stream().map(o -> o.value().sale().id()).distinct().count()).isEqualTo(1);
        assertThat(out.stream().filter(o -> !o.value().replayed()).count()).as("exactly one real save").isEqualTo(1);
        assertThat(rows("select count(*) from sales")).isEqualTo(1);
        assertThat(onHand(w)).isEqualByComparingTo("49");              // taken off the shelf once, not eight times
        assertThat(jdbc.queryForObject("select receipt_no from sales", Long.class)).isEqualTo(1L);
    }

    @Test
    void salesAndDeliveriesAtTheSameTimeStillReconcile() throws Exception {
        World w = world(Unit.PIECE, "10", 20000, 5000, true);
        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            tasks.add(() -> {
                saleService.create(w.cashierId(), w.shopId(), UUID.randomUUID(), cashSale(w, "1", 5000));
                return "sold";
            });
            tasks.add(() -> {
                stockService.receive(w.ownerId(), w.shopId(), w.itemId(),
                        new StockInRequest(UUID.randomUUID(), BigDecimal.ONE, null, 2000L, null));
                return "received";
            });
        }

        List<Outcome<String>> out = race(tasks);

        assertThat(codes(out)).allMatch("OK"::equals);
        assertThat(onHand(w)).isEqualByComparingTo("10");              // 10 - 8 sold + 8 received
        assertThat(rows("select count(*) from stock_movements")).isEqualTo(1 + 8 + 8);
        assertThat(stockService.findMismatches(w.shopId())).isEmpty();
    }

    @Test
    void aDoubleTappedDeliveryAddsStockOnce() throws Exception {
        World w = world(Unit.PIECE, "10", 20000, 5000, true);
        UUID key = UUID.randomUUID();
        List<Callable<MovementResponse>> tasks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            tasks.add(() -> stockService.receive(w.ownerId(), w.shopId(), w.itemId(),
                    new StockInRequest(key, new BigDecimal("5"), null, 10000L, null)));
        }

        List<Outcome<MovementResponse>> out = race(tasks);

        assertThat(codes(out)).allMatch("OK"::equals);
        assertThat(out.stream().map(o -> o.value().id()).distinct().count()).isEqualTo(1);
        assertThat(onHand(w)).isEqualByComparingTo("15");              // 10 + 5, not 10 + 30
        assertThat(rows("select count(*) from stock_movements")).isEqualTo(2);
        assertThat(stockService.findMismatches(w.shopId())).isEmpty();
    }

    @Test
    void openingStockForAnItemCanBeRecordedByOnlyOneOfSeveralAtOnce() throws Exception {
        World w = world(Unit.PIECE, "10", 20000, 5000, true);
        Item fresh = items.save(new Item(w.businessId(), "Bread", Unit.PIECE, null, null));   // never stocked here
        List<Callable<MovementResponse>> tasks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            tasks.add(() -> stockService.openingStock(w.ownerId(), w.shopId(), fresh.getId(),
                    new StockInRequest(UUID.randomUUID(), new BigDecimal("20"), null, 40000L, null)));
        }

        List<Outcome<MovementResponse>> out = race(tasks);

        assertThat(codes(out)).isSubsetOf("OK", "OPENING_ALREADY_SET");
        assertThat(countCode(out, "OK")).isEqualTo(1);
        assertThat(inventoryRepo.findByShopIdAndItemId(w.shopId(), fresh.getId()).orElseThrow().getOnHand())
                .isEqualByComparingTo("20");                           // 20, never 80
        assertThat(stockService.findMismatches(w.shopId())).isEmpty();
    }
}

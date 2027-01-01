package com.dukaclose.api.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.dukaclose.api.auth.User;
import com.dukaclose.api.auth.UserRepository;
import com.dukaclose.api.business.*;
import com.dukaclose.api.common.ApiException;
import com.dukaclose.api.day.OpenDayRequest;
import com.dukaclose.api.day.ShopDayService;
import com.dukaclose.api.inventory.*;
import com.dukaclose.api.sales.CreateSaleRequest;
import com.dukaclose.api.sales.PaymentMethod;
import com.dukaclose.api.sales.SaleService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Fires genuinely simultaneous calls at the real database. Each call runs in its own thread, its own transaction
 * and its own connection. Nothing here is wrapped in a rolled-back test transaction.
 */
@SpringBootTest
@ActiveProfiles("test")
public abstract class AbstractConcurrencyTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected BusinessRepository businesses;
    @Autowired protected ShopRepository shops;
    @Autowired protected UserRepository users;
    @Autowired protected BusinessMembershipRepository businessMemberships;
    @Autowired protected ShopMembershipRepository shopMemberships;
    @Autowired protected ItemRepository items;
    @Autowired protected ShopInventoryRepository inventoryRepo;
    @Autowired protected StockService stockService;
    @Autowired protected InventoryService inventoryService;
    @Autowired protected ShopDayService dayService;
    @Autowired protected SaleService saleService;

    @BeforeEach
    void emptyTestDatabase() {
        assertThat(jdbc.queryForObject("select current_database()", String.class))
                .as("concurrency tests really commit, so they must only ever run against the test database")
                .endsWith("_test");
        truncate();
    }

    @AfterEach
    void cleanUp() {
        truncate();
    }

    /** Reference data the migrations seed and the rest of the schema relies on: never wiped. */
    private static final List<String> SEEDED = List.of("flyway_schema_history", "plans", "platform_settings");

    private void truncate() {
        List<String> tables = jdbc.queryForList("select tablename from pg_tables where schemaname = 'public'", String.class)
                .stream().filter(t -> !SEEDED.contains(t)).toList();
        jdbc.execute("TRUNCATE " + String.join(", ", tables) + " RESTART IDENTITY CASCADE");
    }

    // ------------------------------------------------------------------ one tenant, ready to trade

    protected record World(Business business, Shop shop, User owner, User cashier, Item item) {
        public UUID businessId() { return business.getId(); }
        public UUID shopId() { return shop.getId(); }
        public UUID ownerId() { return owner.getId(); }
        public UUID cashierId() { return cashier.getId(); }
        public UUID itemId() { return item.getId(); }
    }

    /** A business with one shop, an owner, a cashier and one item with stock and a price. */
    protected World world(Unit unit, String stock, long totalCostMinor, long priceMinor, boolean openDay) {
        int n = SEQUENCE.incrementAndGet();
        Business business = businesses.save(new Business("Business " + n));
        Shop shop = shops.save(new Shop(business.getId(), "Shop " + n));
        User owner = users.save(new User("Owner " + n, "+25470009" + String.format("%03d1", n), "hash"));
        User cashier = users.save(new User("Cashier " + n, "+25470009" + String.format("%03d2", n), "hash"));
        businessMemberships.save(new BusinessMembership(business.getId(), owner.getId(), Role.OWNER));
        shopMemberships.save(new ShopMembership(shop.getId(), cashier.getId(), Role.CASHIER));
        Item item = items.save(new Item(business.getId(), unit == Unit.KG ? "Sugar" : "Soda", unit, null, null));

        stockService.receive(owner.getId(), shop.getId(), item.getId(),
                new StockInRequest(UUID.randomUUID(), new BigDecimal(stock), null, totalCostMinor, null));
        inventoryService.update(owner.getId(), shop.getId(), item.getId(),
                new UpdateShopItemRequest(priceMinor, null, BigDecimal.ZERO));
        if (openDay) {
            dayService.open(cashier.getId(), shop.getId(), new OpenDayRequest(0L));
        }
        return new World(business, shop, owner, cashier, item);
    }

    protected CreateSaleRequest cashSale(World w, String quantity, long amountMinor) {
        return new CreateSaleRequest(
                List.of(new CreateSaleRequest.LineRequest(w.itemId(), new BigDecimal(quantity), null)),
                List.of(new CreateSaleRequest.AllocationRequest(PaymentMethod.CASH, amountMinor)), null, null);
    }

    protected BigDecimal onHand(World w) {
        return inventoryRepo.findByShopIdAndItemId(w.shopId(), w.itemId()).orElseThrow().getOnHand();
    }

    protected long rows(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }

    // ----------------------------------------------------------------------------------- the race

    protected record Outcome<T>(T value, Throwable error) {
        public boolean ok() { return error == null; }

        /** "OK", the API error code, or the exception itself when something unexpected went wrong. */
        public String code() {
            if (error == null) return "OK";
            if (error instanceof ApiException api) return api.getCode();
            return error.getClass().getSimpleName() + ": " + error.getMessage();
        }
    }

    protected List<String> codes(List<? extends Outcome<?>> outcomes) {
        return outcomes.stream().map(Outcome::code).toList();
    }

    protected long countCode(List<? extends Outcome<?>> outcomes, String code) {
        return outcomes.stream().filter(o -> o.code().equals(code)).count();
    }

    /**
     * Holds every task at a starting line, releases them all at once, and collects what each one did.
     * A task that takes more than a minute is a deadlock, and fails the test.
     */
    protected <T> List<Outcome<T>> race(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            CountDownLatch ready = new CountDownLatch(tasks.size());
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Outcome<T>>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        return new Outcome<>(task.call(), null);
                    } catch (Throwable t) {
                        return new Outcome<>(null, t);
                    }
                }));
            }
            assertThat(ready.await(20, TimeUnit.SECONDS)).as("every thread reached the starting line").isTrue();
            go.countDown();

            List<Outcome<T>> outcomes = new ArrayList<>();
            for (Future<Outcome<T>> future : futures) {
                outcomes.add(future.get(60, TimeUnit.SECONDS));
            }
            return outcomes;
        } finally {
            pool.shutdownNow();
        }
    }
}

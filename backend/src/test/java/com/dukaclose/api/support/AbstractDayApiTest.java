package com.dukaclose.api.support;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.auth.User;
import com.dukaclose.api.business.Business;
import com.dukaclose.api.business.BusinessMembership;
import com.dukaclose.api.business.Role;
import com.dukaclose.api.business.Shop;
import com.dukaclose.api.business.ShopMembership;
import com.dukaclose.api.day.BusinessClock;
import com.dukaclose.api.inventory.InventoryService;
import com.dukaclose.api.inventory.Item;
import com.dukaclose.api.inventory.ItemRepository;
import com.dukaclose.api.inventory.ShopInventoryRepository;
import com.dukaclose.api.inventory.StockInRequest;
import com.dukaclose.api.inventory.StockService;
import com.dukaclose.api.inventory.Unit;
import com.dukaclose.api.inventory.UpdateShopItemRequest;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

/**
 * One shop with an owner and a cashier, two priced items in stock, and a calendar the test can move forward
 * day by day. Everything after the setup goes through the real API, the way the app uses it.
 *
 *   Sugar: 50 kg in stock at KSh 120 a kg (12000 minor), sells at KSh 190 a kg (19000)
 *   Soda:  48 in stock at KSh 20 each (2000), sells at KSh 50 each (5000)
 *
 * A second business ("outsider") has its own owner and shop, to prove nobody reaches across.
 */
public abstract class AbstractDayApiTest extends AbstractApiTest {

    protected static final String OWNER = "+254700003001";
    protected static final String CASHIER = "+254700003002";
    protected static final String OUTSIDER = "+254700003009";
    protected static final String PW = "pass12345";
    /** A fixed first business day, so dates in assertions never depend on when the tests run. */
    protected static final LocalDate DAY1 = LocalDate.of(2026, 11, 2);

    @MockitoBean protected BusinessClock clock;

    @Autowired protected ItemRepository items;
    @Autowired protected ShopInventoryRepository inventory;
    @Autowired protected StockService stockService;
    @Autowired protected InventoryService inventoryService;
    @Autowired protected JdbcTemplate jdbc;
    @PersistenceContext protected EntityManager em;

    protected LocalDate today;
    protected Business business, outsiderBusiness;
    protected Shop shop, outsiderShop;
    protected User owner, cashier, outsider;
    protected Item sugar, soda;
    protected MockHttpSession ownerSession, cashierSession;

    @BeforeEach
    void dayWorld() throws Exception {
        today = DAY1;
        when(clock.today()).thenAnswer(invocation -> today);

        business = businesses.save(new Business("Duka Yetu"));
        shop = shops.save(new Shop(business.getId(), "Kikuyu"));
        owner = newUser("Akinyi", OWNER, PW);
        cashier = newUser("Otieno", CASHIER, PW);
        businessMemberships.save(new BusinessMembership(business.getId(), owner.getId(), Role.OWNER));
        shopMemberships.save(new ShopMembership(shop.getId(), cashier.getId(), Role.CASHIER));

        outsiderBusiness = businesses.save(new Business("Jirani Stores"));
        outsiderShop = shops.save(new Shop(outsiderBusiness.getId(), "Jirani Main"));
        outsider = newUser("Jirani", OUTSIDER, PW);
        businessMemberships.save(new BusinessMembership(outsiderBusiness.getId(), outsider.getId(), Role.OWNER));

        sugar = items.save(new Item(business.getId(), "Sugar", Unit.KG, null, null));
        soda = items.save(new Item(business.getId(), "Soda", Unit.PIECE, null, null));
        receive(sugar, "50", 600000);
        receive(soda, "48", 96000);
        price(sugar, 19000);
        price(soda, 5000);

        ownerSession = loginAs(OWNER, PW);
        cashierSession = loginAs(CASHIER, PW);
    }

    // ------------------------------------------------------------------ the calendar

    /** Midnight passes. Nothing else happens: an open day stays open until someone closes it. */
    protected void nextDay() {
        today = today.plusDays(1);
    }

    // ------------------------------------------------------------------ stock and prices

    protected void receive(Item item, String quantity, long totalCostMinor) {
        stockService.receive(owner.getId(), shop.getId(), item.getId(),
                new StockInRequest(UUID.randomUUID(), new BigDecimal(quantity), null, totalCostMinor, null));
    }

    protected void price(Item item, long priceMinor) {
        price(item, priceMinor, BigDecimal.ZERO);
    }

    protected void price(Item item, long priceMinor, BigDecimal reorderLevel) {
        inventoryService.update(owner.getId(), shop.getId(), item.getId(), new UpdateShopItemRequest(priceMinor, null, reorderLevel));
    }

    protected BigDecimal onHand(Item item) {
        em.flush();
        em.clear();
        return inventory.findByShopIdAndItemId(shop.getId(), item.getId()).orElseThrow().getOnHand();
    }

    // ------------------------------------------------------------------ URLs

    protected String shopUrl() {
        return "/api/v1/shops/" + shop.getId();
    }

    protected String currentDayUrl() {
        return shopUrl() + "/days/current";
    }

    // ------------------------------------------------------------------ the day

    protected ResultActions openDay(MockHttpSession session, long floatMinor) throws Exception {
        return doPost(session, shopUrl() + "/days", "{\"openingFloatMinor\":%d}".formatted(floatMinor));
    }

    protected ResultActions preview(MockHttpSession session) throws Exception {
        return doGet(session, currentDayUrl() + "/close-preview");
    }

    protected ResultActions count(MockHttpSession session, long countedMinor) throws Exception {
        return doPostWithKey(session, currentDayUrl() + "/cash-counts", UUID.randomUUID().toString(),
                "{\"countedMinor\":%d}".formatted(countedMinor));
    }

    /** Counts the drawer and returns the count's id. */
    protected String countId(MockHttpSession session, long countedMinor) throws Exception {
        return read(count(session, countedMinor).andExpect(status().isCreated()), "$.id");
    }

    protected ResultActions close(MockHttpSession session, String countId, String note) throws Exception {
        return closeWithKey(session, UUID.randomUUID().toString(), countId, note);
    }

    protected ResultActions closeWithKey(MockHttpSession session, String key, String countId, String note) throws Exception {
        String noteJson = note == null ? "null" : "\"" + note + "\"";
        return doPostWithKey(session, currentDayUrl() + "/close", key,
                "{\"cashCountId\":\"%s\",\"note\":%s}".formatted(countId, noteJson));
    }

    /** What the drawer should hold right now, as the server works it out (owners always see it). */
    protected long expectedCash() throws Exception {
        Number expected = JsonPath.read(preview(ownerSession).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.drawer.expectedMinor");
        return expected.longValue();
    }

    /** The owner counts exactly what is expected and closes the day. Returns what was counted. */
    protected long closeTheDay() throws Exception {
        long expected = expectedCash();
        close(ownerSession, countId(ownerSession, expected), null).andExpect(status().isCreated());
        return expected;
    }

    // ------------------------------------------------------------------ sales

    protected static String line(Item item, String quantity) {
        return "{\"itemId\":\"%s\",\"quantity\":%s}".formatted(item.getId(), quantity);
    }

    protected static String pay(String method, long amountMinor) {
        return "{\"method\":\"%s\",\"amountMinor\":%d}".formatted(method, amountMinor);
    }

    protected static String lines(String... lines) {
        return String.join(",", lines);
    }

    protected ResultActions sell(MockHttpSession session, String lines, String... payments) throws Exception {
        return doPostWithKey(session, shopUrl() + "/sales", UUID.randomUUID().toString(),
                "{\"lines\":[%s],\"allocations\":[%s]}".formatted(lines, String.join(",", payments)));
    }

    /** A sale that must succeed. Returns its id. */
    protected String sale(MockHttpSession session, String lines, String... payments) throws Exception {
        return read(sell(session, lines, payments).andExpect(status().isCreated()), "$.id");
    }

    /** Part or all of a sale on deni, for a named customer, due in a week. Returns the sale's JSON. */
    protected String deniSale(MockHttpSession session, String lines, String customerName, String phone,
                              String... payments) throws Exception {
        return doPostWithKey(session, shopUrl() + "/sales", UUID.randomUUID().toString(), """
                {"lines":[%s],"allocations":[%s],"customer":{"name":"%s","phone":"%s"},"dueDate":"%s"}"""
                .formatted(lines, String.join(",", payments), customerName, phone, today.plusDays(7)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    }

    protected ResultActions reverseSale(MockHttpSession session, String saleId) throws Exception {
        return doPost(session, shopUrl() + "/sales/" + saleId + "/reverse", "{\"reason\":\"Rang up by mistake\"}");
    }

    // ------------------------------------------------------------------ money and deni

    protected ResultActions money(MockHttpSession session, String category, String method, long amountMinor)
            throws Exception {
        return doPostWithKey(session, shopUrl() + "/money-movements", UUID.randomUUID().toString(),
                "{\"category\":\"%s\",\"method\":\"%s\",\"amountMinor\":%d,\"note\":\"Test entry\"}"
                        .formatted(category, method, amountMinor));
    }

    protected ResultActions repay(MockHttpSession session, String customerId, String method, long amountMinor)
            throws Exception {
        return doPostWithKey(session, shopUrl() + "/debt-payments", UUID.randomUUID().toString(),
                "{\"customerId\":\"%s\",\"method\":\"%s\",\"amountMinor\":%d}".formatted(customerId, method, amountMinor));
    }

    // ------------------------------------------------------------------ reading responses

    protected static String read(ResultActions result, String path) throws Exception {
        Object value = JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
        return String.valueOf(value);
    }
}

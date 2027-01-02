package com.dukaclose.api.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.business.Shop;
import com.dukaclose.api.support.AbstractReportsApiTest;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Shoes and clothes: one product in many sizes and colours. Every size keeps its own stock, and everything the shop
 * already does with an item must work on a size exactly the same way.
 */
class ProductApiTest extends AbstractReportsApiTest {

    private static final String SHOE_SIZES = """
            {"size":"41","colour":"Black","quantity":3},{"size":"42","colour":"Black","quantity":2},
            {"size":"42","colour":"White","quantity":0}""";

    private String productsUrl() {
        return shopUrl() + "/products";
    }

    private static String shoe(UUID requestId, String name, String variants) {
        return """
                {"requestId":"%s","name":"%s","priceMinor":300000,"lowestPriceMinor":250000,"costEachMinor":180000,
                 "variants":[%s]}""".formatted(requestId, name, variants);
    }

    private ResultActions create(MockHttpSession session, String body) throws Exception {
        return doPost(session, productsUrl(), body);
    }

    private String shoes() throws Exception {
        return read(create(ownerSession, shoe(UUID.randomUUID(), "Nike Air", SHOE_SIZES)).andExpect(status().isCreated()), "$.id");
    }

    private ResultActions stockList() throws Exception {
        return doGet(ownerSession, shopUrl() + "/inventory").andExpect(status().isOk());
    }

    private Object field(String itemName, String field) throws Exception {
        List<Object> found = JsonPath.read(stockList().andReturn().getResponse().getContentAsString(),
                "$[?(@.name == '" + itemName + "')]." + field);
        assertThat(found).as(itemName).hasSize(1);
        return found.get(0);
    }

    private double left(String itemName) throws Exception {
        return ((Number) field(itemName, "onHand")).doubleValue();
    }

    private String id(String itemName) throws Exception {
        return (String) field(itemName, "itemId");
    }

    private String deliver(String itemId, long quantity) {
        return "{\"itemId\":\"%s\",\"quantity\":%d}".formatted(itemId, quantity);
    }

    private ResultActions delivery(String productId, UUID requestId, long costEach, String... lines) throws Exception {
        return doPost(ownerSession, productsUrl() + "/" + productId + "/deliveries",
                "{\"requestId\":\"%s\",\"costEachMinor\":%d,\"lines\":[%s]}".formatted(requestId, costEach, String.join(",", lines)));
    }

    // ---------- adding ----------

    @Test
    void oneFormAddsEverySizeWithItsPriceAndStock() throws Exception {
        Shop second = secondShop("Limuru");
        create(ownerSession, shoe(UUID.randomUUID(), "  Nike   Air ", SHOE_SIZES)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Nike Air"))
                .andExpect(jsonPath("$.variants").value(3))
                .andExpect(jsonPath("$.quantity").value(5));

        assertThat(left("Nike Air, 41, Black")).isEqualTo(3);
        assertThat(left("Nike Air, 42, White")).isZero();
        assertThat(field("Nike Air, 42, Black", "productName")).isEqualTo("Nike Air");
        assertThat(field("Nike Air, 42, Black", "size")).isEqualTo("42");
        assertThat(field("Nike Air, 42, Black", "colour")).isEqualTo("Black");
        assertThat(field("Nike Air, 42, Black", "priceMinor")).isEqualTo(300000);
        assertThat(field("Nike Air, 42, Black", "lowestPriceMinor")).isEqualTo(250000);
        assertThat(((Number) field("Nike Air, 42, Black", "averageCostMinor")).longValue()).isEqualTo(180000);
        assertThat(field("Soda", "productId")).isNull();
        assertThat(stockService.findMismatches(shop.getId())).isEmpty();

        // the other shop sells it at the same price, and has none yet
        doGet(ownerSession, "/api/v1/shops/" + second.getId() + "/inventory")
                .andExpect(jsonPath("$[?(@.name == 'Nike Air, 42, Black')].priceMinor").value(300000))
                .andExpect(jsonPath("$[?(@.name == 'Nike Air, 41, Black')].onHand").value(0));
    }

    @Test
    void savingTheSameFormTwiceAddsItOnce() throws Exception {
        UUID requestId = UUID.randomUUID();
        String first = read(create(ownerSession, shoe(requestId, "Nike Air", SHOE_SIZES)).andExpect(status().isCreated()), "$.id");
        assertThat(read(create(ownerSession, shoe(requestId, "Nike Air", SHOE_SIZES)).andExpect(status().isCreated()), "$.id"))
                .isEqualTo(first);
        assertThat(left("Nike Air, 41, Black")).isEqualTo(3);
        create(ownerSession, shoe(requestId, "Puma", SHOE_SIZES)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
    }

    @Test
    void sizesAloneOrColoursAloneAreEnough() throws Exception {
        create(ownerSession, shoe(UUID.randomUUID(), "Perfume", "{\"size\":\"50 ml\",\"quantity\":4},{\"size\":\"100 ml\"}"))
                .andExpect(status().isCreated());
        create(ownerSession, shoe(UUID.randomUUID(), "Scarf", "{\"colour\":\"Red\",\"quantity\":1}")).andExpect(status().isCreated());
        assertThat(left("Perfume, 50 ml")).isEqualTo(4);
        assertThat(left("Scarf, Red")).isEqualTo(1);
    }

    @Test
    void mistakesAreRefusedAndNothingIsSaved() throws Exception {
        for (String bad : List.of("{\"quantity\":1}", "{\"size\":\" \"}", "{\"size\":\"4,2\"}", "{\"size\":\"42\",\"quantity\":-1}",
                "{\"size\":\"42\",\"quantity\":1.5}", "{\"size\":\"m\"},{\"size\":\" M \"}", "")) {
            create(ownerSession, shoe(UUID.randomUUID(), "Nike Air", bad)).andExpect(status().isBadRequest());
        }
        create(ownerSession, """
                {"requestId":"%s","name":"Nike Air","priceMinor":300000,"variants":[{"size":"42","quantity":2}]}"""
                .formatted(UUID.randomUUID())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COST_REQUIRED"));
        stockList().andExpect(jsonPath("$.length()").value(2));          // still only sugar and soda
    }

    @Test
    void aNameBelongsToOneThingOnly() throws Exception {
        shoes();
        create(ownerSession, shoe(UUID.randomUUID(), "nike air", SHOE_SIZES)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ITEM_NAME_TAKEN"));
        create(ownerSession, shoe(UUID.randomUUID(), "SODA", SHOE_SIZES)).andExpect(status().isConflict());
        doPost(ownerSession, businessUrl() + "/items", "{\"name\":\"Nike AIR\",\"unit\":\"PIECE\"}").andExpect(status().isConflict());
        doPut(ownerSession, businessUrl() + "/items/" + id("Nike Air, 42, Black"), "{\"name\":\"Other\",\"active\":true}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PRODUCT_VARIANT"));
    }

    @Test
    void newSizesTakeThePriceTheOthersHave() throws Exception {
        String product = shoes();
        String url = productsUrl() + "/" + product + "/variants";
        doPost(ownerSession, url, "{\"costEachMinor\":190000,\"variants\":[{\"size\":\"43\",\"colour\":\"Black\",\"quantity\":4}]}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.variants").value(1));
        assertThat(left("Nike Air, 43, Black")).isEqualTo(4);
        assertThat(field("Nike Air, 43, Black", "priceMinor")).isEqualTo(300000);
        assertThat(field("Nike Air, 43, Black", "lowestPriceMinor")).isEqualTo(250000);
        doPost(ownerSession, url, "{\"variants\":[{\"size\":\"42\",\"colour\":\"black\"}]}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("You already have Nike Air, 42, black")));
    }

    // ---------- price and deliveries ----------

    @Test
    void onePriceChangeCoversEverySizeAndIsOneLineInTheHistory() throws Exception {
        today = java.time.LocalDate.now(com.dukaclose.api.day.BusinessClock.ZONE);     // changes are stamped with the real time
        String product = shoes();
        String url = productsUrl() + "/" + product + "/price";
        doPut(ownerSession, url, "{\"priceMinor\":320000}").andExpect(status().isOk());
        for (String size : List.of("41, Black", "42, Black", "42, White")) {
            assertThat(field("Nike Air, " + size, "priceMinor")).isEqualTo(320000);
            assertThat(field("Nike Air, " + size, "lowestPriceMinor")).isNull();
        }
        report(ownerSession, "/audit-events?kind=PRICE_CHANGED")
                .andExpect(jsonPath("$.items[?(@.details.after.item == 'Nike Air')].details.after.priceMinor.length()").exists())
                .andExpect(jsonPath("$.items[?(@.details.after.priceMinor == 320000)].details.after.item").value("Nike Air"));
        report(ownerSession, "/audit-events?kind=ITEM_CREATED")
                .andExpect(jsonPath("$.items[?(@.details.after.name == 'Nike Air')].details.after.variants").value(3));
        doPut(ownerSession, url, "{\"priceMinor\":1000,\"lowestPriceMinor\":1000}").andExpect(status().isBadRequest());
    }

    @Test
    void aDeliveryOfManySizesIsSavedOnce() throws Exception {
        String product = shoes();
        UUID requestId = UUID.randomUUID();
        String black = deliver(id("Nike Air, 42, Black"), 2), white = deliver(id("Nike Air, 42, White"), 5);
        for (int i = 0; i < 2; i++) {                                     // the second is a retry of the first
            delivery(product, requestId, 200000, black, white).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.quantity").value(7));
        }
        assertThat(left("Nike Air, 42, Black")).isEqualTo(4);             // 2 at 1,800 and 2 at 2,000
        assertThat(((Number) field("Nike Air, 42, Black", "averageCostMinor")).longValue()).isEqualTo(190000);
        assertThat(left("Nike Air, 42, White")).isEqualTo(5);

        // the same id with other numbers is a mistake, not a retry
        delivery(product, requestId, 200000, deliver(id("Nike Air, 42, Black"), 3), white).andExpect(status().isConflict());
        delivery(product, requestId, 200000, black, white, deliver(id("Nike Air, 41, Black"), 1)).andExpect(status().isConflict());
        assertThat(left("Nike Air, 41, Black")).isEqualTo(3);
        assertThat(stockService.findMismatches(shop.getId())).isEmpty();
    }

    @Test
    void aDeliveryOnlyTakesSizesOfItsOwnProductAndIsAllOrNothing() throws Exception {
        String product = shoes();
        String good = deliver(id("Nike Air, 42, Black"), 2);
        delivery(product, UUID.randomUUID(), 1, good, deliver(soda.getId().toString(), 1)).andExpect(status().isNotFound());
        delivery(product, UUID.randomUUID(), 1, good, good).andExpect(status().isBadRequest());
        delivery(product, UUID.randomUUID(), 1, good, deliver(id("Nike Air, 41, Black"), 0)).andExpect(status().isBadRequest());
        assertThat(left("Nike Air, 42, Black")).isEqualTo(2);
    }

    // ---------- the rest of the shop treats a size like any item ----------

    @Test
    void aSizeIsSoldBargainedRefundedAndReportedLikeAnyItem() throws Exception {
        shoes();
        String size42 = id("Nike Air, 42, Black");
        openDay(cashierSession, 0).andExpect(status().isCreated());
        String saleId = read(sell(cashierSession,
                "{\"itemId\":\"%s\",\"quantity\":2,\"agreedTotalMinor\":550000}".formatted(size42), pay("CASH", 550000))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lines[0].name").value("Nike Air, 42, Black"))
                .andExpect(jsonPath("$.lines[0].discountMinor").value(50000)), "$.id");
        assertThat(left("Nike Air, 42, Black")).isZero();
        assertThat(left("Nike Air, 41, Black")).isEqualTo(3);                 // the other size is untouched
        report(ownerSession, "/low-stock").andExpect(jsonPath("$.items[?(@.itemName == 'Nike Air, 42, Black')]").exists())
                .andExpect(jsonPath("$.items[?(@.itemName == 'Nike Air, 42, White')]").doesNotExist());   // never stocked

        closeTheDay();
        nextDay();
        openDay(cashierSession, 550000).andExpect(status().isCreated());
        refund(saleId, refundLine(saleLineIds(saleId).get(0), "1", "RESTOCK"), pay("CASH", 275000));
        assertThat(left("Nike Air, 42, Black")).isEqualTo(1);
    }

    // ---------- who may ----------

    @Test
    void onlyTheOwnerOfThisBusinessMayUseThem() throws Exception {
        String product = shoes();
        String item = id("Nike Air, 42, Black");
        MockHttpSession stranger = loginAs(OUTSIDER, PW);
        for (MockHttpSession who : List.of(cashierSession, stranger)) {
            create(who, shoe(UUID.randomUUID(), "Puma", SHOE_SIZES)).andExpect(status().isForbidden());
            doPost(who, productsUrl() + "/" + product + "/variants", "{\"variants\":[{\"size\":\"45\"}]}").andExpect(status().isForbidden());
            doPut(who, productsUrl() + "/" + product + "/price", "{\"priceMinor\":1}").andExpect(status().isForbidden());
            doPost(who, productsUrl() + "/" + product + "/deliveries", "{\"requestId\":\"%s\",\"costEachMinor\":1,\"lines\":[%s]}"
                    .formatted(UUID.randomUUID(), deliver(item, 1))).andExpect(status().isForbidden());
        }
        // an owner naming this product through their own shop
        String theirs = "/api/v1/shops/" + outsiderShop.getId() + "/products/" + product;
        doPut(stranger, theirs + "/price", "{\"priceMinor\":1}").andExpect(status().isNotFound());
        doPost(stranger, theirs + "/variants", "{\"variants\":[{\"size\":\"45\"}]}").andExpect(status().isNotFound());
        assertThat(field("Nike Air, 42, Black", "priceMinor")).isEqualTo(300000);
    }

    // ---------- the import ----------

    private ResultActions importCsv(UUID importId, String csv) throws Exception {
        return doPost(ownerSession, shopUrl() + "/inventory/import?commit=true", "{\"importId\":\"%s\",\"csv\":\"%s\"}"
                .formatted(importId, csv.replace("\n", "\\n"))).andExpect(status().isOk());
    }

    @Test
    void theImportGroupsRowsWithSizesAndCanBeRepeated() throws Exception {
        UUID importId = UUID.randomUUID();
        String csv = "name,size,color,unit,price,quantity,cost\nPuma,41,Black,piece,2500,3,1500\npuma,42,Black,piece,2500,1,1500\nBread,,,piece,60,5,50\n";
        importCsv(importId, csv).andExpect(jsonPath("$.committed").value(true)).andExpect(jsonPath("$.newItems").value(3));
        importCsv(importId, csv).andExpect(jsonPath("$.committed").value(true)).andExpect(jsonPath("$.existingItems").value(3));
        assertThat(left("Puma, 41, Black")).isEqualTo(3);
        assertThat(field("Puma, 41, Black", "productId")).isEqualTo(field("Puma, 42, Black", "productId")).isNotNull();
        assertThat(field("Bread", "productId")).isNull();

        // a new size in a later file joins the same product
        importCsv(UUID.randomUUID(), "name,size,colour,unit,price\nPuma,43,Black,piece,2600\n").andExpect(jsonPath("$.committed").value(true));
        assertThat(field("Puma, 43, Black", "productId")).isEqualTo(field("Puma, 42, Black", "productId"));
    }

    @Test
    void theImportExplainsSizesThatDoNotFit() throws Exception {
        shoes();
        importCsv(UUID.randomUUID(), "name,size,unit,price,pack_name,pack_size\nNike Air,,piece,10,,\nSoda,42,piece,10,,\n"
                + "Adidas,42,kg,10,,\nBata,42,piece,10,Box,6\nVans,42,piece,10,,\nVans,,piece,10,,\nVans,42,piece,10,,\n")
                .andExpect(jsonPath("$.committed").value(false))
                .andExpect(jsonPath("$.errorCount").value(6))
                .andExpect(jsonPath("$.errors[0].message").value(containsString("comes in sizes")))
                .andExpect(jsonPath("$.errors[1].message").value(containsString("already an item without sizes")))
                .andExpect(jsonPath("$.errors[2].message").value(containsString("sold by the piece")))
                .andExpect(jsonPath("$.errors[3].message").value(containsString("cannot have a pack")))
                .andExpect(jsonPath("$.errors[4].message").value(containsString("comes in sizes")))
                .andExpect(jsonPath("$.errors[5].message").value(containsString("appears twice")));
    }
}

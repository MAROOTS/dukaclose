package com.dukaclose.api.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaclose.api.business.Business;
import com.dukaclose.api.business.BusinessMembership;
import com.dukaclose.api.business.Role;
import com.dukaclose.api.day.BusinessClock;
import com.dukaclose.api.support.AbstractReportsApiTest;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/**
 * The change log: every change to prices, items, shops, staff and credit limits, with what it was before and after.
 * It is read through the owner's history, and it never holds a phone number or a password.
 */
class ChangeLogApiTest extends AbstractReportsApiTest {

    private static final String NEW_PASSWORD = "Kahawa-Chungu-77";

    @BeforeEach
    void onTheRealCalendar() {
        today = LocalDate.now(BusinessClock.ZONE);                  // changes are stamped with the real time
    }

    private ResultActions history(String query) throws Exception {
        return report(ownerSession, "/audit-events?" + query).andExpect(status().isOk());
    }

    private ResultActions setShopItem(String itemId, String priceMinor, String reorderLevel) throws Exception {
        return doPut(ownerSession, shopUrl() + "/inventory/" + itemId,
                "{\"priceMinor\":%s,\"reorderLevel\":%s}".formatted(priceMinor, reorderLevel));
    }

    private ResultActions saveItem(String itemId, String json) throws Exception {
        return doPut(ownerSession, businessUrl() + "/items/" + itemId, json);
    }

    // ---------- prices and reorder levels ----------

    @Test
    void priceAndReorderChangesAreLoggedButASaveThatChangesNothingIsNot() throws Exception {
        // the setup gave sugar and soda their first prices: a first price is a change from nothing
        history("category=SETUP").andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[?(@.details.after.item == 'Sugar')].details.after.priceMinor").value(19000))
                .andExpect(jsonPath("$.items[?(@.details.after.item == 'Sugar')].details.before.priceMinor").value(
                        org.hamcrest.Matchers.contains(org.hamcrest.Matchers.nullValue())));

        setShopItem(sugar.getId().toString(), "20000", "5").andExpect(status().isOk());

        history("kind=PRICE_CHANGED").andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.items[?(@.details.after.priceMinor == 20000)].details.before.priceMinor").value(19000))
                .andExpect(jsonPath("$.items[?(@.details.after.priceMinor == 20000)].entityType").value("SHOP_ITEM"))
                .andExpect(jsonPath("$.items[?(@.details.after.priceMinor == 20000)].entityId").value(sugar.getId().toString()))
                .andExpect(jsonPath("$.items[?(@.details.after.priceMinor == 20000)].shopName").value("Kikuyu"))
                .andExpect(jsonPath("$.items[?(@.details.after.priceMinor == 20000)].actorName").value("Akinyi"));
        history("kind=REORDER_LEVEL_CHANGED").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].details.before.reorderLevel").value(0))
                .andExpect(jsonPath("$.items[0].details.after.reorderLevel").value(5));

        // saved again unchanged, and with the same level written differently
        setShopItem(sugar.getId().toString(), "20000", "5").andExpect(status().isOk());
        setShopItem(sugar.getId().toString(), "20000", "5.000").andExpect(status().isOk());
        history("category=SETUP").andExpect(jsonPath("$.totalElements").value(4));
    }

    // ---------- items ----------

    @Test
    void itemsLogTheirCreationRenamingArchivingAndRestoring() throws Exception {
        String salt = read(doPost(ownerSession, businessUrl() + "/items",
                "{\"name\":\"Salt\",\"unit\":\"PIECE\",\"initialPriceMinor\":3000}")
                .andExpect(status().is2xxSuccessful()), "$.id");

        history("kind=ITEM_CREATED").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].entityType").value("ITEM"))
                .andExpect(jsonPath("$.items[0].entityId").value(salt))
                .andExpect(jsonPath("$.items[0].shopId").doesNotExist())                // an item belongs to the business
                .andExpect(jsonPath("$.items[0].details.before").doesNotExist())
                .andExpect(jsonPath("$.items[0].details.after.name").value("Salt"))
                .andExpect(jsonPath("$.items[0].details.after.unit").value("PIECE"));
        // its first price in each shop is a price change too
        history("kind=PRICE_CHANGED").andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.items[?(@.entityId == '" + salt + "')].details.after.priceMinor").value(3000));

        saveItem(salt, "{\"name\":\"Table Salt\",\"active\":true}").andExpect(status().isOk());
        saveItem(salt, "{\"name\":\"Table Salt\",\"active\":true}").andExpect(status().isOk());   // nothing new
        history("kind=ITEM_UPDATED").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].details.before.name").value("Salt"))
                .andExpect(jsonPath("$.items[0].details.after.name").value("Table Salt"));

        // the same pack size written with more decimals is not a change
        String rice = read(doPost(ownerSession, businessUrl() + "/items",
                "{\"name\":\"Rice\",\"unit\":\"KG\",\"packName\":\"Bag\",\"packSize\":25}")
                .andExpect(status().is2xxSuccessful()), "$.id");
        saveItem(rice, "{\"name\":\"Rice\",\"packName\":\"Bag\",\"packSize\":25.000,\"active\":true}")
                .andExpect(status().isOk());
        history("kind=ITEM_UPDATED").andExpect(jsonPath("$.totalElements").value(1));

        saveItem(salt, "{\"name\":\"Table Salt\",\"active\":false}").andExpect(status().isOk());
        saveItem(salt, "{\"name\":\"Table Salt\",\"active\":true}").andExpect(status().isOk());
        history("kind=ITEM_ARCHIVED").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].details.before.active").value(true))
                .andExpect(jsonPath("$.items[0].details.after.active").value(false));
        history("kind=ITEM_RESTORED").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].details.after.active").value(true));

        // a change that is refused leaves nothing in the log
        saveItem(sugar.getId().toString(), "{\"name\":\"Sugar\",\"active\":false}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ITEM_HAS_STOCK"));
        history("kind=ITEM_ARCHIVED").andExpect(jsonPath("$.totalElements").value(1));
        history("category=SETUP").andExpect(jsonPath("$.totalElements").value(8));   // 2 setup prices + 2 created + 1 price + 1 renamed + archived + restored
    }

    // ---------- shops and staff ----------

    @Test
    void shopAndStaffChangesAreLoggedWithoutPhonesOrPasswords() throws Exception {
        onPlan(business, "GROWTH");
        String limuru = read(doPost(ownerSession, "/api/v1/shops",
                "{\"businessId\":\"%s\",\"name\":\"Limuru\"}".formatted(business.getId()))
                .andExpect(status().isCreated()), "$.id");
        history("kind=SHOP_CREATED").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].shopName").value("Limuru"))
                .andExpect(jsonPath("$.items[0].entityId").value(limuru))
                .andExpect(jsonPath("$.items[0].details.after.name").value("Limuru"));

        String wambui = read(doPost(ownerSession, businessUrl() + "/cashiers", """
                {"displayName":"Wambui","phone":"0700003010","password":"%s","shopIds":["%s"]}"""
                .formatted(NEW_PASSWORD, shop.getId())).andExpect(status().isCreated()), "$.userId");
        doPost(ownerSession, "/api/v1/shops/" + limuru + "/cashiers/" + wambui, null).andExpect(status().isNoContent());
        doDelete(ownerSession, "/api/v1/shops/" + limuru + "/cashiers/" + wambui).andExpect(status().isNoContent());
        String staffUrl = businessUrl() + "/cashiers/" + wambui;
        doPost(ownerSession, staffUrl + "/reset-password", "{\"newPassword\":\"Mvua-Kubwa-2027\"}")
                .andExpect(status().isNoContent());
        doPost(ownerSession, staffUrl + "/deactivate", null).andExpect(status().isNoContent());
        doPost(ownerSession, staffUrl + "/deactivate", null).andExpect(status().isNoContent());   // already off: no event
        doPost(ownerSession, staffUrl + "/activate", null).andExpect(status().isNoContent());

        history("kind=CASHIER_CREATED").andExpect(jsonPath("$.items[0].entityId").value(wambui))
                .andExpect(jsonPath("$.items[0].details.after.displayName").value("Wambui"))
                .andExpect(jsonPath("$.items[0].details.after.shops[0]").value("Kikuyu"));
        history("kind=CASHIER_ASSIGNED").andExpect(jsonPath("$.totalElements").value(2));
        history("kind=CASHIER_UNASSIGNED").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].shopName").value("Limuru"))
                .andExpect(jsonPath("$.items[0].details.after.cashier").value("Wambui"));
        history("kind=CASHIER_PASSWORD_RESET").andExpect(jsonPath("$.totalElements").value(1));
        history("kind=CASHIER_DEACTIVATED").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].details.before.active").value(true))
                .andExpect(jsonPath("$.items[0].details.after.active").value(false));
        history("kind=CASHIER_REACTIVATED").andExpect(jsonPath("$.totalElements").value(1));

        String access = history("category=ACCESS").andExpect(jsonPath("$.totalElements").value(7))
                .andReturn().getResponse().getContentAsString();
        assertThat(access).doesNotContain("700003010", "Kahawa", "Mvua", "bcrypt", "password\"");
        em.flush();
        String raw = jdbc.queryForObject("select string_agg(coalesce(before_state::text, '') || after_state::text, ' ') "
                + "from change_events where business_id = ?", String.class, business.getId());
        assertThat(raw).doesNotContain("700003010", "Kahawa", "Mvua", "bcrypt");
    }

    @Test
    void changingYourOwnPasswordIsLoggedInEveryBusinessYouWorkFor() throws Exception {
        doPost(cashierSession, "/api/v1/auth/change-password",
                "{\"currentPassword\":\"wrong-one-99\",\"newPassword\":\"%s\"}".formatted(NEW_PASSWORD))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("WRONG_PASSWORD"));
        doPost(cashierSession, "/api/v1/auth/change-password",
                "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(PW, NEW_PASSWORD))
                .andExpect(status().isOk());

        history("kind=PASSWORD_CHANGED").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].actorName").value("Otieno"))
                .andExpect(jsonPath("$.items[0].entityId").value(cashier.getId().toString()))
                .andExpect(jsonPath("$.items[0].shopId").doesNotExist());

        // the owner runs a second business too: each business's log shows the change
        Business second = businesses.save(new Business("Duka Mbili"));
        businessMemberships.save(new BusinessMembership(second.getId(), owner.getId(), Role.OWNER));
        em.flush();
        doPost(ownerSession, "/api/v1/auth/change-password",
                "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(PW, NEW_PASSWORD))
                .andExpect(status().isOk());
        em.flush();
        String count = "select count(*) from change_events where kind = 'PASSWORD_CHANGED' and actor_id = ? and business_id = ?";
        assertThat(jdbc.queryForObject(count, Long.class, owner.getId(), business.getId())).isEqualTo(1);
        assertThat(jdbc.queryForObject(count, Long.class, owner.getId(), second.getId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from change_events where business_id = ?", Long.class,
                outsiderBusiness.getId())).isZero();
    }

    // ---------- deni ----------

    @Test
    void creditLimitChangesAreLoggedUnderDeni() throws Exception {
        openDay(cashierSession, 0).andExpect(status().isCreated());
        String rose = JsonPath.read(deniSale(cashierSession, line(soda, "1"), "Mama Rose", "0711000111",
                pay("DENI", 5000)), "$.deni.customerId");
        String url = businessUrl() + "/customers/" + rose + "/credit-limit";

        doPut(ownerSession, url, "{\"creditLimitMinor\":50000}").andExpect(status().isOk());
        doPut(ownerSession, url, "{\"creditLimitMinor\":50000}").andExpect(status().isOk());       // unchanged
        doPut(ownerSession, url, "{\"creditLimitMinor\":null}").andExpect(status().isOk());        // no limit

        String json = history("kind=CREDIT_LIMIT_CHANGED").andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[0].category").value("DENI"))
                .andExpect(jsonPath("$.items[0].entityType").value("CUSTOMER"))
                .andExpect(jsonPath("$.items[0].entityId").value(rose))
                .andReturn().getResponse().getContentAsString();
        assertThat((java.util.List<Object>) JsonPath.read(json, "$.items[*].details.after.creditLimitMinor"))
                .containsExactlyInAnyOrder(50000, null);
        assertThat(json).doesNotContain("711000111");                                  // the customer's phone stays out
    }

    // ---------- the log itself ----------

    @Test
    void anEntryCannotBeEdited() {
        em.flush();
        assertThatThrownBy(() -> jdbc.update("update change_events set after_state = '{}'::jsonb where business_id = ?",
                business.getId()))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("change_events is append-only");
    }

    @Test
    void anEntryCannotBeDeleted() {
        em.flush();
        assertThatThrownBy(() -> jdbc.update("delete from change_events where business_id = ?", business.getId()))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("change_events is append-only");
    }

    @Test
    void onlyTheOwnerReadsTheLog() throws Exception {
        MockHttpSession neighbour = loginAs(OUTSIDER, PW);
        report(cashierSession, "/audit-events?category=SETUP").andExpect(status().isForbidden());
        report(neighbour, "/audit-events?category=SETUP").andExpect(status().isForbidden());
        doGet(neighbour, "/api/v1/businesses/" + outsiderBusiness.getId() + "/audit-events?category=SETUP")
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }
}

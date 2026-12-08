package com.project.muse_android.product;

import com.google.gson.Gson;
import com.project.models.Product;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class VinmarkCatalogSelectionTest {
    private final Gson gson = new Gson();
    private final Product fruit = product("2", "20", "kg", 60000, 7, 5, 2);
    private final Product vegetable = product("1", "10", " BÓ ", 18000, 5, 4.5, 1);
    private final Product soldOut = product("3", "10", "Bo\u0301", 18000, 0, 5, 1);
    private final Product unrated = product("4", "10", "Gói", 6000, 10, 0, 0);
    private final List<Product> list = Arrays.asList(unrated, soldOut, fruit, vegetable);

    @Test public void filtersComposeWithCategoryAndActualPrice() {
        VinmarkCatalogSelection.Filters filters = new VinmarkCatalogSelection.Filters(
                Collections.singleton("bó"), 18000L, 18000L, true, 4);
        assertEquals(4, filters.activeGroups());
        assertEquals(Collections.singletonList(vegetable), VinmarkCatalogSelection.select(
                list, "10", filters, VinmarkCatalogSelection.Sort.PRICE_ASC));
        assertTrue(VinmarkCatalogSelection.select(list, "20", filters, VinmarkCatalogSelection.Sort.NEWEST).isEmpty());
    }

    @Test public void sortsUseDisplayedPriceAndReviewsAndPreserveSourceOrderForTies() {
        assertEquals(list, VinmarkCatalogSelection.select(list, "all", VinmarkCatalogSelection.Filters.NONE,
                VinmarkCatalogSelection.Sort.NEWEST));
        assertEquals(Arrays.asList(unrated, soldOut, vegetable, fruit), VinmarkCatalogSelection.select(list, "all",
                VinmarkCatalogSelection.Filters.NONE, VinmarkCatalogSelection.Sort.PRICE_ASC));
        assertEquals(Arrays.asList(fruit, soldOut, vegetable, unrated), VinmarkCatalogSelection.select(list, "all",
                VinmarkCatalogSelection.Filters.NONE, VinmarkCatalogSelection.Sort.PRICE_DESC));
        assertEquals(Arrays.asList(soldOut, fruit, vegetable, unrated), VinmarkCatalogSelection.select(list, "all",
                VinmarkCatalogSelection.Filters.NONE, VinmarkCatalogSelection.Sort.RATING_DESC));
        assertEquals(Arrays.asList(vegetable, soldOut, fruit, unrated), VinmarkCatalogSelection.select(list, "all",
                VinmarkCatalogSelection.Filters.NONE, VinmarkCatalogSelection.Sort.RATING_ASC));
    }

    @Test public void categoryUnitsNormalizeAndKeepPreviouslySelectedUnitsAvailable() {
        Map<String, String> units = VinmarkCatalogSelection.units(list, "10", Collections.singleton("kg"));
        assertEquals(3, units.size());
        assertTrue(units.containsKey("bó"));
        assertEquals("kg", units.get("kg"));
        assertEquals(Collections.singleton("kg"), VinmarkCatalogSelection.units(list, "20",
                Collections.emptySet()).keySet());
    }

    private Product product(String id, String category, String unit, int price, int stock,
                            double rating, int reviewCount) {
        return gson.fromJson("{\"_id\":\"" + id + "\",\"category\":\"" + category + "\",\"unit\":\"" + unit
                + "\",\"price\":" + price + ",\"discountPrice\":1,\"stock\":" + stock + ",\"rating\":" + rating
                + ",\"reviewCount\":" + reviewCount + ",\"status\":\"active\"}", Product.class);
    }
}

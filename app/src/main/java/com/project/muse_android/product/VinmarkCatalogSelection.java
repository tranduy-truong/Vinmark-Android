package com.project.muse_android.product;

import com.project.models.Product;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class VinmarkCatalogSelection {
    private static final Comparator<Product> REVIEWED_FIRST = Comparator.comparing(p -> p.getReviewCount() == 0);

    enum Sort {
        NEWEST("Mới nhất", null),
        PRICE_ASC("Giá thấp đến cao", Comparator.comparingDouble(Product::getSaleUnitPrice)),
        PRICE_DESC("Giá cao đến thấp", Comparator.comparingDouble(Product::getSaleUnitPrice).reversed()),
        RATING_DESC("Đánh giá cao đến thấp", REVIEWED_FIRST.thenComparing(
                Comparator.comparingDouble(Product::getRating).reversed())),
        RATING_ASC("Đánh giá thấp đến cao", REVIEWED_FIRST.thenComparingDouble(Product::getRating));

        final String label;
        final Comparator<Product> comparator;

        Sort(String label, Comparator<Product> comparator) {
            this.label = label;
            this.comparator = comparator;
        }
    }

    static final class Filters {
        static final Filters NONE = new Filters(Collections.emptySet(), null, null, false, 0);

        final Set<String> units;
        final Long minPrice;
        final Long maxPrice;
        final boolean inStock;
        final int minRating;

        Filters(Set<String> units, Long minPrice, Long maxPrice, boolean inStock, int minRating) {
            this.units = Collections.unmodifiableSet(new HashSet<>(units));
            this.minPrice = minPrice;
            this.maxPrice = maxPrice;
            this.inStock = inStock;
            this.minRating = minRating;
        }

        int activeGroups() {
            int count = 0;
            if (!units.isEmpty()) count++;
            if (minPrice != null || maxPrice != null) count++;
            if (inStock) count++;
            if (minRating > 0) count++;
            return count;
        }

        boolean matches(Product product) {
            double price = product.getSaleUnitPrice();
            return (!inStock || product.getStock() > 0)
                    && (units.isEmpty() || units.contains(unitKey(product.getUnit())))
                    && (minPrice == null || price >= minPrice)
                    && (maxPrice == null || price <= maxPrice)
                    && (minRating == 0 || product.getReviewCount() > 0 && product.getRating() >= minRating);
        }
    }

    static List<Product> select(List<Product> products, String categoryId, Filters filters, Sort sort) {
        List<Product> result = new ArrayList<>();
        for (Product product : products) {
            if (product != null && isVisible(product) && matchesCategory(product, categoryId)
                    && filters.matches(product)) {
                result.add(product);
            }
        }
        // The catalog API already returns the newest entries first, including across price and rating ties.
        if (sort.comparator != null) result.sort(sort.comparator);
        return result;
    }

    static Map<String, String> units(List<Product> products, String categoryId, Set<String> selected) {
        Map<String, String> labels = new LinkedHashMap<>();
        for (Product product : products) {
            if (product == null || !isVisible(product)) continue;
            String key = unitKey(product.getUnit());
            if (!key.isEmpty() && (matchesCategory(product, categoryId) || selected.contains(key))) {
                labels.putIfAbsent(key, product.getUnit().trim());
            }
        }
        // Keep an applied unit available to deselect even if the latest catalog no longer contains it.
        for (String key : selected) labels.putIfAbsent(key, key);
        List<String> keys = new ArrayList<>(labels.keySet());
        Collator collator = Collator.getInstance(Locale.forLanguageTag("vi-VN"));
        keys.sort((first, second) -> collator.compare(labels.get(first), labels.get(second)));
        Map<String, String> ordered = new LinkedHashMap<>();
        for (String key : keys) ordered.put(key, labels.get(key));
        return ordered;
    }

    private static boolean isVisible(Product product) {
        return product.getStatus() == null || "active".equalsIgnoreCase(product.getStatus());
    }

    private static boolean matchesCategory(Product product, String categoryId) {
        return categoryId == null || "all".equals(categoryId) || categoryId.equals(product.getCategory());
    }

    private static String unitKey(String unit) {
        return unit == null ? "" : Normalizer.normalize(unit.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFC);
    }
}

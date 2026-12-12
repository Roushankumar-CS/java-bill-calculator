package com.example.billcalculator.model;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Illustrative state tariff preset loaded from YAML.
 */
public record StatePreset(
        String id,
        String name,
        String label,
        String lastUpdated,
        String sourceNote,
        boolean doubleSlabsForBiMonthly,
        BigDecimal sunlightHoursPerDay,
        Map<ConsumerCategory, CategoryTariff> categories) {

    public StatePreset {
        categories = Map.copyOf(categories);
    }

    public CategoryTariff tariffFor(ConsumerCategory category) {
        CategoryTariff tariff = categories.get(category);
        if (tariff == null) {
            throw new IllegalArgumentException("Category " + category.displayName() + " is not configured for " + name + ".");
        }
        return tariff;
    }
}

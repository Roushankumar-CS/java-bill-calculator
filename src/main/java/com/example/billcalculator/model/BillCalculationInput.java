package com.example.billcalculator.model;

import java.math.BigDecimal;

/**
 * Inputs for calculating a single electricity bill.
 */
public record BillCalculationInput(
        String stateId,
        ConsumerCategory category,
        int units,
        BigDecimal sanctionedLoadKw,
        BillingPeriod billingPeriod,
        TouUnits touUnits,
        CategoryTariff customTariff) {

    public BillCalculationInput {
        if (category == null) {
            category = ConsumerCategory.DOMESTIC;
        }
        if (billingPeriod == null) {
            billingPeriod = BillingPeriod.MONTHLY;
        }
        if (sanctionedLoadKw == null) {
            sanctionedLoadKw = BigDecimal.ONE;
        }
    }
}

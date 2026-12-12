package com.example.billcalculator.model;

import java.math.BigDecimal;

/**
 * Configurable subsidy rules: optional free-unit threshold and/or flat bill discount.
 */
public record SubsidyRule(
        int freeUnits,
        Integer freeUnitsMaxConsumption,
        BigDecimal flatDiscount) {

    public static SubsidyRule none() {
        return new SubsidyRule(0, null, BigDecimal.ZERO);
    }
}

package com.example.billcalculator.model;

import java.math.BigDecimal;

/**
 * Time-of-Day multipliers applied to peak, normal, and off-peak consumption.
 */
public record TouMultipliers(BigDecimal peak, BigDecimal normal, BigDecimal offPeak) {

    public static TouMultipliers standard() {
        return new TouMultipliers(BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE);
    }
}

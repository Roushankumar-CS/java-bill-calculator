package com.example.billcalculator.model;

import java.math.BigDecimal;

/**
 * Rooftop solar generation, savings, payback, and CO2 estimate.
 */
public record SolarEstimate(
        String stateId,
        String stateName,
        String currency,
        BigDecimal rooftopKw,
        BigDecimal sunlightHoursPerDay,
        BigDecimal systemCostPerKw,
        BigDecimal totalSystemCost,
        int monthlyUnitsGenerated,
        int referenceMonthlyConsumption,
        BigDecimal billBeforeSolar,
        BigDecimal billAfterSolar,
        BigDecimal monthlySavings,
        BigDecimal annualSavings,
        BigDecimal paybackYears,
        BigDecimal annualCo2AvoidedKg,
        String netMeteringNote,
        String subsidyNote) {}

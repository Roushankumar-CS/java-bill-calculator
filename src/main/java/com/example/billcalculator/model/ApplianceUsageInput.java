package com.example.billcalculator.model;

import java.math.BigDecimal;

/**
 * Input row for one appliance in the Appliance Estimator.
 */
public record ApplianceUsageInput(
        String id,
        String name,
        int watts,
        BigDecimal hoursPerDay,
        int quantity) {}

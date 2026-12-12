package com.example.billcalculator.model;

import java.math.BigDecimal;

/**
 * Result of reverse-calculating approximate units from a target bill amount.
 */
public record ReverseEstimate(
        BigDecimal targetBill,
        int estimatedUnits,
        Bill billAtEstimatedUnits,
        String note) {}

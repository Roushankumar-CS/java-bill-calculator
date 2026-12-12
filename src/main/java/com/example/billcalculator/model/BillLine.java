package com.example.billcalculator.model;

import java.math.BigDecimal;

/**
 * One slab row in the calculated bill breakdown.
 */
public record BillLine(String slabName, int units, BigDecimal rate, BigDecimal amount) {}

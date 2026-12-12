package com.example.billcalculator.model;

import java.math.BigDecimal;

/**
 * One state row in the cross-state comparison table and chart.
 */
public record StateComparisonRow(
        int rank,
        String stateId,
        String stateName,
        String presetLabel,
        BigDecimal totalBill,
        BigDecimal effectiveRatePerUnit,
        BigDecimal netEnergyCharge,
        BigDecimal fixedCharge,
        BigDecimal subsidyDiscount) {}

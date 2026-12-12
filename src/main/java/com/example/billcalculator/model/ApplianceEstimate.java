package com.example.billcalculator.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Appliance estimation result with per-appliance monthly kWh, estimated cost share, and full bill.
 */
public record ApplianceEstimate(
        int totalMonthlyUnits,
        Bill estimatedBill,
        List<ApplianceCostRow> rankedAppliances) {

    public ApplianceEstimate {
        rankedAppliances = List.copyOf(rankedAppliances);
    }

    public record ApplianceCostRow(
            String id,
            String name,
            int watts,
            BigDecimal hoursPerDay,
            int quantity,
            BigDecimal monthlyUnits,
            BigDecimal estimatedMonthlyCost,
            BigDecimal sharePercent) {}
}

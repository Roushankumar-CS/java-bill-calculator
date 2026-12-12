package com.example.billcalculator.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Complete electricity bill calculation result with Indian tariff line items and subtotals.
 */
public record Bill(
        String stateId,
        String stateName,
        String presetLabel,
        String lastUpdated,
        String sourceNote,
        ConsumerCategory category,
        BillingPeriod billingPeriod,
        BigDecimal sanctionedLoadKw,
        int units,
        String currency,
        List<BillLine> lines,
        BigDecimal energyCharge,
        BigDecimal touAdjustment,
        BigDecimal grossEnergyCharge,
        int freeUnitsApplied,
        BigDecimal subsidyDiscount,
        BigDecimal netEnergyCharge,
        BigDecimal fixedCharge,
        BigDecimal fppcaPaisePerUnit,
        BigDecimal fppcaCharge,
        BigDecimal dutyPercent,
        BigDecimal electricityDuty,
        BigDecimal meterRent,
        BigDecimal otherCharges,
        BigDecimal subtotalBeforeRounding,
        BigDecimal roundingAdjustment,
        BigDecimal totalBill,
        BigDecimal effectiveRatePerUnit,
        String explanation) {

    public Bill {
        lines = List.copyOf(lines);
    }
}

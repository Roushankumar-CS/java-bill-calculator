package com.example.billcalculator.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Complete tariff schedule for one consumer category within a state or custom tariff.
 */
public record CategoryTariff(
        FixedChargeType fixedChargeType,
        BigDecimal fixedCharge,
        BigDecimal fppcaPaisePerUnit,
        BigDecimal dutyPercent,
        BigDecimal meterRent,
        BigDecimal otherCharges,
        boolean roundToNearestRupee,
        SubsidyRule subsidy,
        TouMultipliers touMultipliers,
        List<Slab> slabs) {

    public CategoryTariff {
        slabs = List.copyOf(slabs);
        if (subsidy == null) {
            subsidy = SubsidyRule.none();
        }
        if (touMultipliers == null) {
            touMultipliers = TouMultipliers.standard();
        }
    }
}

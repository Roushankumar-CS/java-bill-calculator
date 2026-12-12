package com.example.billcalculator.web;

import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.TouUnits;
import com.example.billcalculator.service.BillCalculatorService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * JSON request payload for {@code POST /api/calculate}.
 */
public record CalculationRequest(
        String state,
        ConsumerCategory category,
        BillingPeriod billingPeriod,
        @DecimalMin(value = "0.00", message = "Sanctioned load must be between 0 and 1000 kW.")
        @DecimalMax(value = "1000.00", message = "Sanctioned load must be between 0 and 1000 kW.")
        BigDecimal sanctionedLoadKw,
        @Min(value = 0, message = "Units must be between 0 and " + BillCalculatorService.MAX_UNITS + ".")
        @Max(value = BillCalculatorService.MAX_UNITS, message = "Units must be between 0 and " + BillCalculatorService.MAX_UNITS + ".")
        Integer units,
        @Valid TouUnitsRequest touUnits) {

    public record TouUnitsRequest(
            @NotNull(message = "peakUnits is required when using ToD.")
            @Min(value = 0, message = "peakUnits cannot be negative.")
            Integer peakUnits,
            @NotNull(message = "normalUnits is required when using ToD.")
            @Min(value = 0, message = "normalUnits cannot be negative.")
            Integer normalUnits,
            @NotNull(message = "offPeakUnits is required when using ToD.")
            @Min(value = 0, message = "offPeakUnits cannot be negative.")
            Integer offPeakUnits) {

        public TouUnits toDomain() {
            return new TouUnits(peakUnits, normalUnits, offPeakUnits);
        }
    }
}

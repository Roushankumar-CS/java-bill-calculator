package com.example.billcalculator.web;

import com.example.billcalculator.service.BillCalculatorService;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * JSON request payload for {@code POST /api/solar/estimate}.
 */
public record SolarEstimateRequest(
        String state,
        @NotNull(message = "rooftopKw is required and must be between 0.5 and 500 kW.")
        @DecimalMin(value = "0.5", message = "rooftopKw must be between 0.5 and 500 kW.")
        @DecimalMax(value = "500.0", message = "rooftopKw must be between 0.5 and 500 kW.")
        BigDecimal rooftopKw,
        @DecimalMin(value = "1.0", message = "sunlightHours must be between 1 and 12.")
        @DecimalMax(value = "12.0", message = "sunlightHours must be between 1 and 12.")
        BigDecimal sunlightHours,
        @DecimalMin(value = "1000.00", message = "systemCostPerKw must be between 1000 and 500000.")
        @DecimalMax(value = "500000.00", message = "systemCostPerKw must be between 1000 and 500000.")
        BigDecimal systemCostPerKw,
        @Min(value = 0, message = "monthlyConsumption must be between 0 and 100000.")
        @Max(value = BillCalculatorService.MAX_UNITS, message = "monthlyConsumption must be between 0 and 100000.")
        Integer monthlyConsumption) {}

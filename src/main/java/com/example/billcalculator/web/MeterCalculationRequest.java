package com.example.billcalculator.web;

import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.service.MeterReadingService;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * JSON request payload for {@code POST /api/meter/calculate}.
 */
public record MeterCalculationRequest(
        String state,
        ConsumerCategory category,
        BillingPeriod billingPeriod,
        @DecimalMin(value = "0.00", message = "Sanctioned load must be between 0 and 1000 kW.")
        @DecimalMax(value = "1000.00", message = "Sanctioned load must be between 0 and 1000 kW.")
        BigDecimal sanctionedLoadKw,
        @NotNull(message = "previousReading is required.")
        @Min(value = 0, message = "previousReading must be between 0 and 9999999.")
        @Max(value = MeterReadingService.MAX_METER_READING, message = "previousReading must be between 0 and 9999999.")
        Integer previousReading,
        @NotNull(message = "currentReading is required.")
        @Min(value = 0, message = "currentReading must be between 0 and 9999999.")
        @Max(value = MeterReadingService.MAX_METER_READING, message = "currentReading must be between 0 and 9999999.")
        Integer currentReading) {}

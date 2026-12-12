package com.example.billcalculator.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Defaults for the Appliance Estimator and Solar Estimator tools loaded from YAML.
 */
@Validated
@ConfigurationProperties(prefix = "toolkit")
public record ToolkitProperties(
        @NotNull @Valid SolarDefaults solar,
        @NotEmpty @Valid List<ApplianceDefault> appliances) {

    public record SolarDefaults(
            @NotNull @DecimalMin("1.0") BigDecimal defaultSunlightHoursPerDay,
            @NotNull @DecimalMin("1000.00") BigDecimal systemCostPerKw,
            @NotNull @DecimalMin("0.10") BigDecimal performanceRatio,
            @NotNull @DecimalMin("0.10") BigDecimal co2KgPerKwh,
            @Positive int defaultReferenceMonthlyUnits) {}

    public record ApplianceDefault(
            @NotBlank String id,
            @NotBlank String name,
            @Positive int watts,
            @NotNull @DecimalMin("0.0") BigDecimal defaultHoursPerDay,
            int defaultQuantity) {}
}

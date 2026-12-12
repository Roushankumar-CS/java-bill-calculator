package com.example.billcalculator.web;

import com.example.billcalculator.model.ApplianceUsageInput;
import com.example.billcalculator.model.ConsumerCategory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

/**
 * JSON request payload for {@code POST /api/appliances/estimate}.
 */
public record ApplianceEstimateRequest(
        String state,
        ConsumerCategory category,
        @DecimalMin(value = "0.10", message = "Sanctioned load must be between 0.10 and 1000 kW.")
        @DecimalMax(value = "1000.00", message = "Sanctioned load must be between 0.10 and 1000 kW.")
        BigDecimal sanctionedLoadKw,
        @NotEmpty(message = "At least one appliance item is required.")
        @Valid List<ApplianceItemRequest> appliances) {

    public List<ApplianceUsageInput> toDomainItems() {
        return appliances.stream()
                .map(a -> new ApplianceUsageInput(
                        a.id() == null || a.id().isBlank() ? a.name() : a.id(),
                        a.name(),
                        a.watts(),
                        a.hoursPerDay(),
                        a.quantity()))
                .toList();
    }

    public record ApplianceItemRequest(
            String id,
            @NotBlank(message = "Appliance name is required.")
            String name,
            @NotNull(message = "Appliance watts is required.")
            @Min(value = 0, message = "Watts must be between 0 and 50000.")
            @Max(value = 50_000, message = "Watts must be between 0 and 50000.")
            Integer watts,
            @NotNull(message = "hoursPerDay is required.")
            @DecimalMin(value = "0.0", message = "hoursPerDay must be between 0 and 24.")
            @DecimalMax(value = "24.0", message = "hoursPerDay must be between 0 and 24.")
            BigDecimal hoursPerDay,
            @NotNull(message = "quantity is required.")
            @Min(value = 0, message = "quantity must be between 0 and 100.")
            @Max(value = 100, message = "quantity must be between 0 and 100.")
            Integer quantity) {}
}

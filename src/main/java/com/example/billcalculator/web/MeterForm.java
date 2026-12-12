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
 * Form backing object for the Smart Meter Reading calculator page.
 */
public class MeterForm {

    private String stateId = "delhi";

    @NotNull(message = "{validation.category.required}")
    private ConsumerCategory category = ConsumerCategory.DOMESTIC;

    @NotNull(message = "{validation.period.required}")
    private BillingPeriod billingPeriod = BillingPeriod.MONTHLY;

    @NotNull(message = "{validation.load.required}")
    @DecimalMin(value = "0.10", message = "{validation.load.range}")
    @DecimalMax(value = "1000.00", message = "{validation.load.range}")
    private BigDecimal sanctionedLoadKw = new BigDecimal("2.0");

    @NotNull(message = "{validation.meter.previousRequired}")
    @Min(value = 0, message = "{validation.meter.range}")
    @Max(value = MeterReadingService.MAX_METER_READING, message = "{validation.meter.range}")
    private Integer previousReading;

    @NotNull(message = "{validation.meter.currentRequired}")
    @Min(value = 0, message = "{validation.meter.range}")
    @Max(value = MeterReadingService.MAX_METER_READING, message = "{validation.meter.range}")
    private Integer currentReading;

    public String getStateId() {
        return stateId;
    }

    public void setStateId(String stateId) {
        this.stateId = stateId;
    }

    public ConsumerCategory getCategory() {
        return category;
    }

    public void setCategory(ConsumerCategory category) {
        this.category = category;
    }

    public BillingPeriod getBillingPeriod() {
        return billingPeriod;
    }

    public void setBillingPeriod(BillingPeriod billingPeriod) {
        this.billingPeriod = billingPeriod;
    }

    public BigDecimal getSanctionedLoadKw() {
        return sanctionedLoadKw;
    }

    public void setSanctionedLoadKw(BigDecimal sanctionedLoadKw) {
        this.sanctionedLoadKw = sanctionedLoadKw;
    }

    public Integer getPreviousReading() {
        return previousReading;
    }

    public void setPreviousReading(Integer previousReading) {
        this.previousReading = previousReading;
    }

    public Integer getCurrentReading() {
        return currentReading;
    }

    public void setCurrentReading(Integer currentReading) {
        this.currentReading = currentReading;
    }
}

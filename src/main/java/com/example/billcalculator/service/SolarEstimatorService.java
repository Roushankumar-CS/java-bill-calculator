package com.example.billcalculator.service;

import com.example.billcalculator.config.ToolkitProperties;
import com.example.billcalculator.model.Bill;
import com.example.billcalculator.model.BillCalculationInput;
import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.SolarEstimate;
import com.example.billcalculator.model.StatePreset;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Service;

/**
 * Estimates rooftop solar monthly generation, bill savings, payback period, and CO2 avoided.
 */
@Service
public class SolarEstimatorService {

    private static final BigDecimal DAYS_PER_MONTH = BigDecimal.valueOf(30);
    private static final BigDecimal MONTHS_PER_YEAR = BigDecimal.valueOf(12);
    private static final BigDecimal MAX_ROOFTOP_KW = new BigDecimal("500.00");

    private final ToolkitProperties toolkitProperties;
    private final TariffCatalogService tariffCatalogService;
    private final BillCalculatorService billCalculatorService;

    public SolarEstimatorService(
            ToolkitProperties toolkitProperties,
            TariffCatalogService tariffCatalogService,
            BillCalculatorService billCalculatorService) {
        this.toolkitProperties = toolkitProperties;
        this.tariffCatalogService = tariffCatalogService;
        this.billCalculatorService = billCalculatorService;
    }

    public SolarEstimate estimate(
            String stateId,
            BigDecimal rooftopKw,
            BigDecimal sunlightHoursOverride,
            BigDecimal systemCostPerKwOverride,
            Integer referenceMonthlyConsumption) {
        if (rooftopKw == null || rooftopKw.compareTo(new BigDecimal("0.5")) < 0 || rooftopKw.compareTo(MAX_ROOFTOP_KW) > 0) {
            throw new IllegalArgumentException("Rooftop solar size must be between 0.5 and 500 kW.");
        }

        StatePreset state = tariffCatalogService.getState(stateId);
        ToolkitProperties.SolarDefaults defaults = toolkitProperties.solar();

        BigDecimal sunlightHours = sunlightHoursOverride != null
                ? sunlightHoursOverride
                : (state.sunlightHoursPerDay() != null
                        ? state.sunlightHoursPerDay()
                        : defaults.defaultSunlightHoursPerDay());

        if (sunlightHours.compareTo(BigDecimal.ONE) < 0 || sunlightHours.compareTo(BigDecimal.valueOf(12)) > 0) {
            throw new IllegalArgumentException("Sunlight hours/day must be between 1 and 12.");
        }

        BigDecimal costPerKw = systemCostPerKwOverride != null
                ? systemCostPerKwOverride
                : defaults.systemCostPerKw();
        if (costPerKw.compareTo(new BigDecimal("1000")) < 0 || costPerKw.compareTo(new BigDecimal("500000")) > 0) {
            throw new IllegalArgumentException("System cost per kW must be between 1,000 and 500,000.");
        }

        int monthlyGenerated = rooftopKw
                .multiply(sunlightHours)
                .multiply(DAYS_PER_MONTH)
                .multiply(defaults.performanceRatio())
                .setScale(0, RoundingMode.HALF_UP)
                .intValue();

        int refUnits = referenceMonthlyConsumption != null
                ? referenceMonthlyConsumption
                : Math.max(monthlyGenerated, defaults.defaultReferenceMonthlyUnits());
        if (refUnits < 0 || refUnits > BillCalculatorService.MAX_UNITS) {
            throw new IllegalArgumentException("Monthly consumption must be between 0 and 100,000 kWh.");
        }

        BigDecimal loadKw = rooftopKw.max(BigDecimal.ONE);
        Bill beforeSolar = billCalculatorService.calculate(new BillCalculationInput(
                state.id(), ConsumerCategory.DOMESTIC, refUnits, loadKw, BillingPeriod.MONTHLY, null, null));
        int netGridUnits = Math.max(0, refUnits - monthlyGenerated);
        Bill afterSolar = billCalculatorService.calculate(new BillCalculationInput(
                state.id(), ConsumerCategory.DOMESTIC, netGridUnits, loadKw, BillingPeriod.MONTHLY, null, null));

        BigDecimal monthlySavings = beforeSolar.totalBill().subtract(afterSolar.totalBill())
                .max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal annualSavings = monthlySavings.multiply(MONTHS_PER_YEAR).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalSystemCost = rooftopKw.multiply(costPerKw).setScale(2, RoundingMode.HALF_UP);
        BigDecimal paybackYears = annualSavings.signum() > 0
                ? totalSystemCost.divide(annualSavings, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal annualCo2AvoidedKg = BigDecimal.valueOf(monthlyGenerated * 12L)
                .multiply(defaults.co2KgPerKwh())
                .setScale(2, RoundingMode.HALF_UP);

        return new SolarEstimate(
                state.id(),
                state.name(),
                tariffCatalogService.currency(),
                rooftopKw.setScale(2, RoundingMode.HALF_UP),
                sunlightHours.setScale(2, RoundingMode.HALF_UP),
                costPerKw.setScale(2, RoundingMode.HALF_UP),
                totalSystemCost,
                monthlyGenerated,
                refUnits,
                beforeSolar.totalBill(),
                afterSolar.totalBill(),
                monthlySavings,
                annualSavings,
                paybackYears,
                annualCo2AvoidedKg,
                "Net metering rules (export credit, banking period, and settlement rate) vary by state SERC and DISCOM.",
                "Central/state rooftop solar subsidy schemes (such as PM Surya Ghar) and eligibility caps change periodically—verify current terms before ordering.");
    }
}

package com.example.billcalculator.service;

import com.example.billcalculator.config.ToolkitProperties;
import com.example.billcalculator.model.ApplianceEstimate;
import com.example.billcalculator.model.ApplianceEstimate.ApplianceCostRow;
import com.example.billcalculator.model.ApplianceUsageInput;
import com.example.billcalculator.model.Bill;
import com.example.billcalculator.model.BillCalculationInput;
import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.ConsumerCategory;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Estimates monthly kWh consumption and bill share by household/shop appliance.
 */
@Service
public class ApplianceEstimatorService {

    private static final BigDecimal DAYS_PER_MONTH = BigDecimal.valueOf(30);
    private static final BigDecimal WATTS_PER_KW = BigDecimal.valueOf(1000);
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal MAX_HOURS_PER_DAY = BigDecimal.valueOf(24);

    private final ToolkitProperties toolkitProperties;
    private final BillCalculatorService billCalculatorService;

    public ApplianceEstimatorService(
            ToolkitProperties toolkitProperties,
            BillCalculatorService billCalculatorService) {
        this.toolkitProperties = toolkitProperties;
        this.billCalculatorService = billCalculatorService;
    }

    public List<ApplianceUsageInput> defaultAppliances() {
        return toolkitProperties.appliances().stream()
                .map(a -> new ApplianceUsageInput(
                        a.id(),
                        a.name(),
                        a.watts(),
                        a.defaultHoursPerDay(),
                        a.defaultQuantity()))
                .toList();
    }

    public ApplianceEstimate estimate(
            String stateId,
            ConsumerCategory category,
            BigDecimal sanctionedLoadKw,
            List<ApplianceUsageInput> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Provide at least one appliance to estimate.");
        }

        List<ComputedAppliance> computed = new ArrayList<>();
        BigDecimal totalKwhDecimal = BigDecimal.ZERO;

        for (ApplianceUsageInput item : items) {
            validateItem(item);
            if (item.quantity() == 0 || item.hoursPerDay().signum() == 0 || item.watts() == 0) {
                computed.add(new ComputedAppliance(item, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)));
                continue;
            }
            BigDecimal monthlyKwh = BigDecimal.valueOf(item.watts())
                    .multiply(item.hoursPerDay())
                    .multiply(BigDecimal.valueOf(item.quantity()))
                    .multiply(DAYS_PER_MONTH)
                    .divide(WATTS_PER_KW, 2, RoundingMode.HALF_UP);
            computed.add(new ComputedAppliance(item, monthlyKwh));
            totalKwhDecimal = totalKwhDecimal.add(monthlyKwh);
        }

        int totalUnits = totalKwhDecimal.setScale(0, RoundingMode.HALF_UP).intValue();
        if (totalUnits > BillCalculatorService.MAX_UNITS) {
            throw new IllegalArgumentException(
                    "Estimated monthly consumption (" + totalUnits + " kWh) exceeds the 100,000 kWh limit.");
        }

        Bill bill = billCalculatorService.calculate(new BillCalculationInput(
                stateId,
                category == null ? ConsumerCategory.DOMESTIC : category,
                totalUnits,
                sanctionedLoadKw,
                BillingPeriod.MONTHLY,
                null,
                null));

        List<ApplianceCostRow> ranked = new ArrayList<>();
        for (ComputedAppliance entry : computed) {
            BigDecimal share = totalKwhDecimal.signum() > 0
                    ? entry.monthlyKwh().multiply(ONE_HUNDRED).divide(totalKwhDecimal, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal cost = totalKwhDecimal.signum() > 0
                    ? bill.totalBill().multiply(entry.monthlyKwh()).divide(totalKwhDecimal, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            ApplianceUsageInput src = entry.input();
            ranked.add(new ApplianceCostRow(
                    src.id(),
                    src.name(),
                    src.watts(),
                    src.hoursPerDay().setScale(2, RoundingMode.HALF_UP),
                    src.quantity(),
                    entry.monthlyKwh(),
                    cost,
                    share));
        }

        ranked.sort(Comparator.comparing(ApplianceCostRow::monthlyUnits).reversed());
        return new ApplianceEstimate(totalUnits, bill, ranked);
    }

    private static void validateItem(ApplianceUsageInput item) {
        if (item.name() == null || item.name().isBlank()) {
            throw new IllegalArgumentException("Appliance name must not be blank.");
        }
        if (item.watts() < 0 || item.watts() > 50_000) {
            throw new IllegalArgumentException("Wattage for " + item.name() + " must be between 0 and 50,000 W.");
        }
        if (item.hoursPerDay() == null
                || item.hoursPerDay().signum() < 0
                || item.hoursPerDay().compareTo(MAX_HOURS_PER_DAY) > 0) {
            throw new IllegalArgumentException("Hours/day for " + item.name() + " must be between 0 and 24.");
        }
        if (item.quantity() < 0 || item.quantity() > 100) {
            throw new IllegalArgumentException("Quantity for " + item.name() + " must be between 0 and 100.");
        }
    }

    private record ComputedAppliance(ApplianceUsageInput input, BigDecimal monthlyKwh) {}
}

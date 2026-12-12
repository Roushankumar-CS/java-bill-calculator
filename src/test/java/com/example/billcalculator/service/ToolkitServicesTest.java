package com.example.billcalculator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.example.billcalculator.model.ApplianceEstimate;
import com.example.billcalculator.model.ApplianceUsageInput;
import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.ReverseEstimate;
import com.example.billcalculator.model.SolarEstimate;
import com.example.billcalculator.model.StateComparisonRow;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class ToolkitServicesTest {

    @Autowired
    private ApplianceEstimatorService applianceEstimatorService;

    @Autowired
    private ReverseBillService reverseBillService;

    @Autowired
    private SolarEstimatorService solarEstimatorService;

    @Autowired
    private StateComparisonService stateComparisonService;

    @Autowired
    private BillCalculatorService billCalculatorService;

    @Test
    void reverseCalculatorRoundTripsBillAmount() {
        var expectedBill = billCalculatorService.calculate(new com.example.billcalculator.model.BillCalculationInput(
                "legacy-sample", ConsumerCategory.DOMESTIC, 250, BigDecimal.ONE, BillingPeriod.MONTHLY, null, null));

        ReverseEstimate reverse = reverseBillService.estimateUnitsForBill(
                "legacy-sample",
                ConsumerCategory.DOMESTIC,
                BigDecimal.ONE,
                BillingPeriod.MONTHLY,
                expectedBill.totalBill());

        assertThat(reverse.estimatedUnits()).isEqualTo(250);
        assertThat(reverse.billAtEstimatedUnits().totalBill()).isEqualByComparingTo("1152.50");
    }

    @Test
    void applianceEstimatorRanksHighestConsumerFirst() {
        List<ApplianceUsageInput> items = List.of(
                new ApplianceUsageInput("led", "LED Bulb", 10, new BigDecimal("5"), 2), // 3 kWh
                new ApplianceUsageInput("ac", "Split AC", 1500, new BigDecimal("6"), 1) // 270 kWh
                );

        ApplianceEstimate estimate = applianceEstimatorService.estimate(
                "legacy-sample", ConsumerCategory.DOMESTIC, BigDecimal.ONE, items);

        assertThat(estimate.totalMonthlyUnits()).isEqualTo(273);
        assertThat(estimate.rankedAppliances()).hasSize(2);
        assertThat(estimate.rankedAppliances().get(0).id()).isEqualTo("ac");
        assertThat(estimate.rankedAppliances().get(0).monthlyUnits()).isEqualByComparingTo("270.00");
    }

    @Test
    void solarEstimatorComputesGenerationPaybackAndCo2() {
        SolarEstimate estimate = solarEstimatorService.estimate(
                "maharashtra",
                new BigDecimal("3.0"),
                new BigDecimal("5.0"),
                new BigDecimal("50000"),
                400);

        // 3 kW * 5 hrs * 30 days * 0.80 PR = 360 kWh/month
        assertThat(estimate.monthlyUnitsGenerated()).isEqualTo(360);
        assertThat(estimate.totalSystemCost()).isEqualByComparingTo("150000.00");
        assertThat(estimate.monthlySavings()).isPositive();
        assertThat(estimate.paybackYears()).isPositive();
        // 360 * 12 * 0.82 = 3542.40 kg CO2
        assertThat(estimate.annualCo2AvoidedKg()).isEqualByComparingTo("3542.40");
    }

    @Test
    void solarEstimatorRejectsOutOfRangeKw() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> solarEstimatorService.estimate(
                        "delhi", new BigDecimal("0.1"), null, null, null));
    }

    @Test
    void stateComparisonRanksAllConfiguredStates() {
        List<StateComparisonRow> rows = stateComparisonService.compareStates(
                250, ConsumerCategory.DOMESTIC, new BigDecimal("2.0"), BillingPeriod.MONTHLY);

        assertThat(rows.size()).isGreaterThanOrEqualTo(5);
        assertThat(rows.get(0).rank()).isEqualTo(1);
        for (int i = 1; i < rows.size(); i++) {
            assertThat(rows.get(i).totalBill()).isGreaterThanOrEqualTo(rows.get(i - 1).totalBill());
        }
    }
}

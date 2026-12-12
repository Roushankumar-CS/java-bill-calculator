package com.example.billcalculator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.example.billcalculator.config.TariffProperties;
import com.example.billcalculator.config.TariffProperties.CategoryTariffProperty;
import com.example.billcalculator.config.TariffProperties.SlabProperty;
import com.example.billcalculator.config.TariffProperties.StatePresetProperty;
import com.example.billcalculator.config.TariffProperties.SubsidyProperty;
import com.example.billcalculator.config.TariffProperties.TouMultipliersProperty;
import com.example.billcalculator.model.Bill;
import com.example.billcalculator.model.BillCalculationInput;
import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.CategoryTariff;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.FixedChargeType;
import com.example.billcalculator.model.Slab;
import com.example.billcalculator.model.SubsidyRule;
import com.example.billcalculator.model.TouMultipliers;
import com.example.billcalculator.model.TouUnits;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IndianBillingRulesTest {

    private BillCalculatorService service;

    @BeforeEach
    void setUp() {
        CategoryTariffProperty domesticSubsidy = new CategoryTariffProperty(
                FixedChargeType.PER_KW,
                new BigDecimal("40.00"),
                new BigDecimal("25.00"),
                new BigDecimal("5.00"),
                new BigDecimal("15.00"),
                new BigDecimal("10.00"),
                false,
                new SubsidyProperty(200, 200, new BigDecimal("0.00")),
                null,
                List.of(
                        new SlabProperty("0–200", 200, new BigDecimal("3.00")),
                        new SlabProperty("Above 200", null, new BigDecimal("5.00"))));

        CategoryTariffProperty commercialTou = new CategoryTariffProperty(
                FixedChargeType.PER_KW,
                new BigDecimal("150.00"),
                new BigDecimal("-20.00"),
                new BigDecimal("10.00"),
                new BigDecimal("25.00"),
                BigDecimal.ZERO,
                true,
                null,
                new TouMultipliersProperty(
                        new BigDecimal("1.20"),
                        new BigDecimal("1.00"),
                        new BigDecimal("0.85")),
                List.of(new SlabProperty("All commercial units", null, new BigDecimal("8.00"))));

        StatePresetProperty testState = new StatePresetProperty(
                "Test State",
                "Illustrative sample - verify with your DISCOM's latest tariff order",
                "2026-01-01",
                "Unit test preset",
                true,
                new BigDecimal("5.0"),
                Map.of(
                        ConsumerCategory.DOMESTIC, domesticSubsidy,
                        ConsumerCategory.COMMERCIAL, commercialTou));

        service = new BillCalculatorService(new TariffProperties("Rs", "test-state", Map.of("test-state", testState)));
    }

    @Test
    void appliesPositiveFppcaAndPerKwFixedChargeAndMeterRent() {
        // 250 units exceeds 200 max consumption -> subsidy does NOT apply.
        // Energy: 200*3 + 50*5 = 850.00
        // Fixed (3 kW * 40): 120.00
        // FPPCA (250 * 25 paise / 100): 62.50
        // Duty (5% of 850): 42.50
        // Meter rent: 15.00, Other: 10.00 -> Total: 1100.00
        Bill bill = service.calculate(new BillCalculationInput(
                "test-state",
                ConsumerCategory.DOMESTIC,
                250,
                new BigDecimal("3.0"),
                BillingPeriod.MONTHLY,
                null,
                null));

        assertThat(bill.freeUnitsApplied()).isZero();
        assertThat(bill.subsidyDiscount()).isEqualByComparingTo("0.00");
        assertThat(bill.fixedCharge()).isEqualByComparingTo("120.00");
        assertThat(bill.fppcaCharge()).isEqualByComparingTo("62.50");
        assertThat(bill.electricityDuty()).isEqualByComparingTo("42.50");
        assertThat(bill.meterRent()).isEqualByComparingTo("15.00");
        assertThat(bill.otherCharges()).isEqualByComparingTo("10.00");
        assertThat(bill.totalBill()).isEqualByComparingTo("1100.00");
    }

    @Test
    void appliesFreeUnitsSubsidyWhenWithinThreshold() {
        // 150 units <= 200 -> 150 units energy (450.00) waived, duty = 0.00
        // Fixed (2 kW * 40): 80.00, FPPCA (150 * 0.25): 37.50, Meter: 15.00, Other: 10.00 -> 142.50
        Bill bill = service.calculate(new BillCalculationInput(
                "test-state",
                ConsumerCategory.DOMESTIC,
                150,
                new BigDecimal("2.0"),
                BillingPeriod.MONTHLY,
                null,
                null));

        assertThat(bill.freeUnitsApplied()).isEqualTo(150);
        assertThat(bill.subsidyDiscount()).isEqualByComparingTo("450.00");
        assertThat(bill.netEnergyCharge()).isEqualByComparingTo("0.00");
        assertThat(bill.electricityDuty()).isEqualByComparingTo("0.00");
        assertThat(bill.totalBill()).isEqualByComparingTo("142.50");
    }

    @Test
    void doublesSlabsAndFixedChargesForBiMonthlyState() {
        // 300 units in bi-monthly with doubleSlabs=true: 0-400 slab applies -> 300*3 = 900.00
        // Also free-units max consumption doubles (200 -> 400), so 300 units is free!
        // Fixed (2 kW * 40 * 2 months): 160.00, FPPCA: 75.00, Meter: 30.00, Other: 20.00 -> 285.00
        Bill bill = service.calculate(new BillCalculationInput(
                "test-state",
                ConsumerCategory.DOMESTIC,
                300,
                new BigDecimal("2.0"),
                BillingPeriod.BI_MONTHLY,
                null,
                null));

        assertThat(bill.lines()).hasSize(1);
        assertThat(bill.freeUnitsApplied()).isEqualTo(300);
        assertThat(bill.fixedCharge()).isEqualByComparingTo("160.00");
        assertThat(bill.meterRent()).isEqualByComparingTo("30.00");
        assertThat(bill.otherCharges()).isEqualByComparingTo("20.00");
        assertThat(bill.totalBill()).isEqualByComparingTo("285.00");
    }

    @Test
    void appliesNegativeFppcaAndTouAndNearestRupeeRounding() {
        // Peak 100 * 1.20 = 120, Normal 100 * 1.00 = 100, Off-peak 100 * 0.85 = 85 -> weighted 305 / 300
        // Base energy = 300 * 8 = 2400.00; Gross after ToD = 2400 * 305 / 300 = 2440.00 (+40.00)
        // Fixed (2 kW * 150) = 300.00
        // FPPCA (300 * -20 paise / 100) = -60.00
        // Duty (10% of 2440) = 244.00
        // Meter = 25.00 -> Subtotal = 2949.00
        Bill bill = service.calculate(new BillCalculationInput(
                "test-state",
                ConsumerCategory.COMMERCIAL,
                300,
                new BigDecimal("2.0"),
                BillingPeriod.MONTHLY,
                new TouUnits(100, 100, 100),
                null));

        assertThat(bill.energyCharge()).isEqualByComparingTo("2400.00");
        assertThat(bill.touAdjustment()).isEqualByComparingTo("40.00");
        assertThat(bill.grossEnergyCharge()).isEqualByComparingTo("2440.00");
        assertThat(bill.fppcaCharge()).isEqualByComparingTo("-60.00");
        assertThat(bill.totalBill()).isEqualByComparingTo("2949.00");
    }

    @Test
    void roundsToNearestRupeeWhenConfigured() {
        CategoryTariff roundedTariff = new CategoryTariff(
                FixedChargeType.FLAT,
                new BigDecimal("10.40"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                true,
                SubsidyRule.none(),
                TouMultipliers.standard(),
                List.of(new Slab("All", null, new BigDecimal("3.05"))));

        // 1 unit: 3.05 + 10.40 = 13.45 -> rounds to 13.00 (-0.45)
        Bill down = service.calculate(new BillCalculationInput(
                "custom", ConsumerCategory.DOMESTIC, 1, BigDecimal.ONE, BillingPeriod.MONTHLY, null, roundedTariff));
        assertThat(down.subtotalBeforeRounding()).isEqualByComparingTo("13.45");
        assertThat(down.roundingAdjustment()).isEqualByComparingTo("-0.45");
        assertThat(down.totalBill()).isEqualByComparingTo("13.00");

        // 2 units: 6.10 + 10.40 = 16.50 -> HALF_UP rounds to 17.00 (+0.50)
        Bill up = service.calculate(new BillCalculationInput(
                "custom", ConsumerCategory.DOMESTIC, 2, BigDecimal.ONE, BillingPeriod.MONTHLY, null, roundedTariff));
        assertThat(up.subtotalBeforeRounding()).isEqualByComparingTo("16.50");
        assertThat(up.roundingAdjustment()).isEqualByComparingTo("0.50");
        assertThat(up.totalBill()).isEqualByComparingTo("17.00");
    }

    @Test
    void rejectsTouForDomesticCategory() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.calculate(new BillCalculationInput(
                        "test-state",
                        ConsumerCategory.DOMESTIC,
                        100,
                        BigDecimal.ONE,
                        BillingPeriod.MONTHLY,
                        new TouUnits(50, 30, 20),
                        null)))
                .withMessageContaining("Time-of-Day");
    }
}

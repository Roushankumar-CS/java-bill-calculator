package com.example.billcalculator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.example.billcalculator.config.TariffProperties;
import com.example.billcalculator.config.TariffProperties.CategoryTariffProperty;
import com.example.billcalculator.config.TariffProperties.SlabProperty;
import com.example.billcalculator.config.TariffProperties.StatePresetProperty;
import com.example.billcalculator.model.Bill;
import com.example.billcalculator.model.BillLine;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.FixedChargeType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BillCalculatorServiceTest {

    private BillCalculatorService service;

    @BeforeEach
    void setUp() {
        CategoryTariffProperty legacyDomestic = new CategoryTariffProperty(
                FixedChargeType.FLAT,
                new BigDecimal("50.00"),
                BigDecimal.ZERO,
                new BigDecimal("5.00"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                false,
                null,
                null,
                List.of(
                        new SlabProperty("First 100 units (1–100)", 100, new BigDecimal("3.00")),
                        new SlabProperty("Next 100 units (101–200)", 100, new BigDecimal("4.50")),
                        new SlabProperty("Next 100 units (201–300)", 100, new BigDecimal("6.00")),
                        new SlabProperty("Above 300 units (301+)", null, new BigDecimal("7.50"))));

        StatePresetProperty legacyState = new StatePresetProperty(
                "Legacy Sample",
                "Illustrative sample - verify with your DISCOM's latest tariff order",
                "2026-01-01",
                "Original sample tariff preset",
                false,
                new BigDecimal("5.0"),
                Map.of(ConsumerCategory.DOMESTIC, legacyDomestic));

        TariffProperties tariff = new TariffProperties(
                "Rs",
                "legacy-sample",
                Map.of("legacy-sample", legacyState));
        service = new BillCalculatorService(tariff);
    }

    @ParameterizedTest(name = "{0} units -> total {1}")
    @CsvSource({
        "0, 50.00",
        "100, 365.00",
        "101, 369.73",
        "250, 1152.50",
        "300, 1467.50",
        "500, 3042.50"
    })
    void calculatesExpectedTotalForSampleSlabs(int units, String expectedTotal) {
        Bill bill = service.calculate(units);

        assertThat(bill.totalBill()).isEqualByComparingTo(new BigDecimal(expectedTotal));
        assertThat(bill.totalBill().scale()).isEqualTo(2);
    }

    @Test
    void breaksDown250UnitsAcrossSlabs() {
        Bill bill = service.calculate(250);

        assertThat(bill.lines()).containsExactly(
                new BillLine("First 100 units (1–100)", 100, new BigDecimal("3.00"), new BigDecimal("300.00")),
                new BillLine("Next 100 units (101–200)", 100, new BigDecimal("4.50"), new BigDecimal("450.00")),
                new BillLine("Next 100 units (201–300)", 50, new BigDecimal("6.00"), new BigDecimal("300.00")));
        assertThat(bill.energyCharge()).isEqualByComparingTo("1050.00");
        assertThat(bill.fixedCharge()).isEqualByComparingTo("50.00");
        assertThat(bill.electricityDuty()).isEqualByComparingTo("52.50");
        assertThat(bill.totalBill()).isEqualByComparingTo("1152.50");
    }

    @Test
    void appliesOnlyFixedChargeAtZeroUnits() {
        Bill bill = service.calculate(0);

        assertThat(bill.lines()).isEmpty();
        assertThat(bill.energyCharge()).isEqualByComparingTo("0.00");
        assertThat(bill.fixedCharge()).isEqualByComparingTo("50.00");
        assertThat(bill.electricityDuty()).isEqualByComparingTo("0.00");
        assertThat(bill.totalBill()).isEqualByComparingTo("50.00");
    }

    @Test
    void rejectsNegativeUnits() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.calculate(-1))
                .withMessageContaining("0 and 100000");
    }

    @Test
    void rejectsUnitsAboveMaximum() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.calculate(100_001))
                .withMessageContaining("0 and 100000");
    }
}

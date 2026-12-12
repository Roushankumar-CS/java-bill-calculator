package com.example.billcalculator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.MeterCalculationResult;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class MeterReadingServiceTest {

    @Autowired
    private MeterReadingService meterReadingService;

    @Test
    void calculatesUnitsAndDelegatesToLegacySampleBill() {
        MeterCalculationResult result = meterReadingService.calculateFromReadings(
                "legacy-sample",
                ConsumerCategory.DOMESTIC,
                BigDecimal.ONE,
                BillingPeriod.MONTHLY,
                1200,
                1450);

        assertThat(result.previousReading()).isEqualTo(1200);
        assertThat(result.currentReading()).isEqualTo(1450);
        assertThat(result.consumedUnits()).isEqualTo(250);
        assertThat(result.bill().totalBill()).isEqualByComparingTo("1152.50");
    }

    @Test
    void includesOfficialPaymentLinksForConfiguredState() {
        MeterCalculationResult result = meterReadingService.calculateFromReadings(
                "delhi",
                ConsumerCategory.DOMESTIC,
                new BigDecimal("2.0"),
                BillingPeriod.MONTHLY,
                5000,
                5250);

        assertThat(result.consumedUnits()).isEqualTo(250);
        assertThat(result.paymentLinks()).isNotEmpty();
        assertThat(result.paymentLinks().get(0).url()).startsWith("https://");
    }

    @Test
    void rejectsCurrentReadingLowerThanPrevious() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> meterReadingService.calculateFromReadings(
                        "delhi", ConsumerCategory.DOMESTIC, BigDecimal.ONE, BillingPeriod.MONTHLY, 2000, 1950))
                .withMessageContaining("cannot be lower");
    }

    @Test
    void extractsPlausibleReadingFromOcrText() {
        assertThat(meterReadingService.extractCandidateReading("kWh 04582.5 PF 0.99"))
                .contains(4582);
        assertThat(meterReadingService.extractCandidateReading("Reading: 12O45 kWh"))
                .contains(12045);
        assertThat(meterReadingService.extractCandidateReading("no numbers here"))
                .isEmpty();
    }
}

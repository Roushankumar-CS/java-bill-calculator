package com.example.billcalculator.service;

import com.example.billcalculator.model.Bill;
import com.example.billcalculator.model.BillCalculationInput;
import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.MeterCalculationResult;
import com.example.billcalculator.model.StatePreset;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * Computes unit consumption from previous and current meter readings,
 * delegates billing to {@link BillCalculatorService}, and parses OCR digit candidates.
 */
@Service
public class MeterReadingService {

    public static final int MAX_METER_READING = 9_999_999;
    private static final Pattern DIGIT_GROUP_PATTERN = Pattern.compile("\\b\\d{1,7}(?:\\.\\d{1,2})?\\b");

    private final BillCalculatorService billCalculatorService;
    private final TariffCatalogService tariffCatalogService;

    public MeterReadingService(
            BillCalculatorService billCalculatorService,
            TariffCatalogService tariffCatalogService) {
        this.billCalculatorService = billCalculatorService;
        this.tariffCatalogService = tariffCatalogService;
    }

    public MeterCalculationResult calculateFromReadings(
            String stateId,
            ConsumerCategory category,
            BigDecimal sanctionedLoadKw,
            BillingPeriod billingPeriod,
            int previousReading,
            int currentReading) {
        if (previousReading < 0 || previousReading > MAX_METER_READING) {
            throw new IllegalArgumentException(
                    "Previous meter reading must be between 0 and " + MAX_METER_READING + ".");
        }
        if (currentReading < 0 || currentReading > MAX_METER_READING) {
            throw new IllegalArgumentException(
                    "Current meter reading must be between 0 and " + MAX_METER_READING + ".");
        }
        if (currentReading < previousReading) {
            throw new IllegalArgumentException(
                    "Current meter reading (" + currentReading + ") cannot be lower than previous reading (" + previousReading + ").");
        }

        int consumedUnits = currentReading - previousReading;
        if (consumedUnits > BillCalculatorService.MAX_UNITS) {
            throw new IllegalArgumentException(
                    "Consumed units (" + consumedUnits + ") cannot exceed " + BillCalculatorService.MAX_UNITS + ".");
        }

        Bill bill = billCalculatorService.calculate(new BillCalculationInput(
                stateId,
                category == null ? ConsumerCategory.DOMESTIC : category,
                consumedUnits,
                sanctionedLoadKw,
                billingPeriod == null ? BillingPeriod.MONTHLY : billingPeriod,
                null,
                null));

        StatePreset state = tariffCatalogService.getState(stateId);
        return new MeterCalculationResult(
                previousReading,
                currentReading,
                consumedUnits,
                bill,
                state.paymentLinks());
    }

    /**
     * Extracts the most plausible whole-kWh meter reading from raw OCR text.
     */
    public Optional<Integer> extractCandidateReading(String rawOcrText) {
        if (rawOcrText == null || rawOcrText.isBlank()) {
            return Optional.empty();
        }
        String normalized = normalizeOcrTokens(rawOcrText);
        Matcher matcher = DIGIT_GROUP_PATTERN.matcher(normalized);

        return matcher.results()
                .map(r -> r.group().split("\\.")[0])
                .map(Integer::parseInt)
                .filter(val -> val >= 0 && val <= MAX_METER_READING)
                // Prefer typical 4-6 digit meter counter values over stray 1-2 digit labels
                .max(Comparator.comparingInt(MeterReadingService::scoreCandidate));
    }

    private static String normalizeOcrTokens(String input) {
        String[] tokens = input.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String token : tokens) {
            String cleaned = token.replace(",", "");
            if (looksMostlyNumeric(cleaned)) {
                cleaned = cleaned
                        .replace('O', '0')
                        .replace('o', '0')
                        .replace('I', '1')
                        .replace('l', '1')
                        .replace('S', '5')
                        .replace('B', '8');
            }
            sb.append(cleaned).append(' ');
        }
        return sb.toString();
    }

    private static boolean looksMostlyNumeric(String token) {
        int digits = 0;
        for (int i = 0; i < token.length(); i++) {
            if (Character.isDigit(token.charAt(i))) {
                digits++;
            }
        }
        return digits > 0 && digits * 2 >= token.length();
    }

    private static int scoreCandidate(int value) {
        int len = String.valueOf(value).length();
        if (len >= 4 && len <= 6) {
            return 100 + len;
        }
        return len;
    }
}

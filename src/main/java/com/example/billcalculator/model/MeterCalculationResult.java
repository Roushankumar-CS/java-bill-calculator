package com.example.billcalculator.model;

import java.util.List;

/**
 * Meter-reading consumption and calculated electricity bill result.
 */
public record MeterCalculationResult(
        int previousReading,
        int currentReading,
        int consumedUnits,
        Bill bill,
        List<PaymentLink> paymentLinks) {

    public MeterCalculationResult {
        paymentLinks = paymentLinks == null ? List.of() : List.copyOf(paymentLinks);
    }
}

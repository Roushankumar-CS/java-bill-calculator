package com.example.billcalculator.model;

/**
 * Billing cycle duration.
 */
public enum BillingPeriod {
    MONTHLY(1, "Monthly"),
    BI_MONTHLY(2, "Bi-Monthly (2 Months)");

    private final int months;
    private final String displayName;

    BillingPeriod(int months, String displayName) {
        this.months = months;
        this.displayName = displayName;
    }

    public int months() {
        return months;
    }

    public String displayName() {
        return displayName;
    }
}

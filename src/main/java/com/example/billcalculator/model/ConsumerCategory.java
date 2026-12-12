package com.example.billcalculator.model;

/**
 * Supported Indian electricity consumer categories.
 */
public enum ConsumerCategory {
    DOMESTIC("Domestic (LT)"),
    COMMERCIAL("Commercial"),
    AGRICULTURE("Agriculture"),
    SMALL_INDUSTRY("Small Industry");

    private final String displayName;

    ConsumerCategory(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public boolean supportsTou() {
        return this == COMMERCIAL || this == SMALL_INDUSTRY;
    }
}

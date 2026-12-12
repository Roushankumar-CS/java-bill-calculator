package com.example.billcalculator.model;

/**
 * Units split across Time-of-Day periods.
 */
public record TouUnits(int peakUnits, int normalUnits, int offPeakUnits) {

    public TouUnits {
        if (peakUnits < 0 || normalUnits < 0 || offPeakUnits < 0) {
            throw new IllegalArgumentException("Time-of-Day units must not be negative.");
        }
    }

    public int totalUnits() {
        return peakUnits + normalUnits + offPeakUnits;
    }
}

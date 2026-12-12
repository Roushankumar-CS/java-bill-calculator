package com.example.billcalculator.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Defines a consumption slab. A {@code null} {@code units} cap represents an open-ended top slab.
 */
public record Slab(String name, Integer units, BigDecimal rate) {

    public Slab {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Slab name must not be blank");
        }
        if (units != null && units <= 0) {
            throw new IllegalArgumentException("Slab units cap must be positive when specified");
        }
        Objects.requireNonNull(rate, "Slab rate must not be null");
        if (rate.signum() < 0) {
            throw new IllegalArgumentException("Slab rate must not be negative");
        }
    }
}

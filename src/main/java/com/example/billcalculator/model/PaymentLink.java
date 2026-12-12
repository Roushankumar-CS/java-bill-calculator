package com.example.billcalculator.model;

/**
 * Official DISCOM / utility bill-payment portal link for a state preset.
 */
public record PaymentLink(String provider, String url, String note) {}

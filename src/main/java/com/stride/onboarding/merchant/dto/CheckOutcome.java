package com.stride.onboarding.merchant.dto;

/** Result returned by a KYB check provider. */
public record CheckOutcome(String provider, String result) {}

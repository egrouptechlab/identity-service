package com.stride.identity.merchant.provider;

/** Result returned by a KYB check provider. */
public record CheckOutcome(String provider, String result) {}

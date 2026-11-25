package com.stride.onboarding.merchant.dto;
/** Feature state used to derive a merchant's stage and effective status. */
public record FeatureState(String feature, String status, boolean synced, boolean liveInService) {
}

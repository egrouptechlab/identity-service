package com.stride.identity.merchant.model;
/** Feature state used to derive a merchant's stage and effective status. */
public record FeatureState(MerchantFeature feature, String status, boolean synced, boolean liveInService) {
}

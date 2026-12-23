package com.stride.identity.merchant.model;

import com.stride.identity.platform.reference.OrganisationProductStatus;

/** Feature state used to derive a merchant's stage and effective status. */
public record FeatureState(MerchantFeature feature, OrganisationProductStatus status, boolean synced, boolean liveInService) {}

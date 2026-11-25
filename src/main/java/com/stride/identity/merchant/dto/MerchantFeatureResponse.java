package com.stride.identity.merchant.dto;

import com.stride.identity.merchant.model.MerchantFeature;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MerchantFeatureResponse(MerchantFeature feature, String status, String statusDescription, Boolean synced) {
    public MerchantFeatureResponse(final MerchantFeature feature, final String status) {
        this(feature, status, null, null);
    }
}

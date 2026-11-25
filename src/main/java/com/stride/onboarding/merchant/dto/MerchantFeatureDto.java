package com.stride.onboarding.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MerchantFeatureDto(String feature, String status, String statusDescription, Boolean synced) {
    public MerchantFeatureDto(final String feature, final String status) {
        this(feature, status, null, null);
    }
}

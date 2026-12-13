package com.stride.identity.merchant.dto;

import com.stride.identity.merchant.model.MerchantFeature;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
/** Response describing a merchant product feature and its effective state. */
public record MerchantFeatureResponse(MerchantFeature feature, String status, String statusDescription, Boolean synced) {
    public MerchantFeatureResponse(final MerchantFeature feature, final String status) {
        this(feature, status, null, null);
    }
}

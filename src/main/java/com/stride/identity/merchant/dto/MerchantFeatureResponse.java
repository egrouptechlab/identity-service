package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.stride.identity.merchant.model.MerchantFeature;
import lombok.Builder;
import lombok.Value;

/**
 * A merchant product feature and its state. {@code statusDescription} is always sent, null when there
 * is none; only the profile adds {@code synced}, whether the owning service has synced it.
 */
@Value
@Builder
public class MerchantFeatureResponse {
    MerchantFeature feature;
    String status;
    String statusDescription;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    Boolean synced;
}

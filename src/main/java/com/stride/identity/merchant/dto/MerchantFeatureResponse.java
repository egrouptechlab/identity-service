package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.stride.identity.merchant.model.MerchantFeature;
import lombok.Builder;
import lombok.Value;

/**
 * A merchant product feature and its state. The list shows only feature and status; the profile
 * adds the status description and whether the owning service has synced it.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MerchantFeatureResponse {
    MerchantFeature feature;
    String status;
    String statusDescription;
    Boolean synced;
}

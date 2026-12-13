package com.stride.identity.merchant.dto;

import lombok.Builder;
import lombok.Getter;
import java.time.Instant;
import java.util.List;

/**
 * Merchant summary shared by the paged list, stage board, and profile response. Stage, effective
 * status, KYB status, and feature summaries are derived for display rather than editable fields.
 */
@Builder(toBuilder = true)
@Getter
public class MerchantRowResponse {
    private final Long id;
    private final String legalName;
    private final String tradingName;
    private final String registrationNumber;
    private final String countryCode;
    private final String merchantCode;
    private final String status;
    private final String kybStatus;
    private final String stage;
    private final String effectiveStatus;
    private final List<MerchantFeatureResponse> features;
    private final long documentCount;
    private final Instant createdAt;
    private final Instant updatedAt;
}

package com.stride.identity.merchant.dto;

import lombok.Builder;
import lombok.Getter;
import java.time.Instant;
import java.util.List;

/**
 * Merchant summary shared by the paged list, stage board, and profile response. Stage, effective
 * status, KYB status, feature summaries, counts and {@code createdBy} are derived for display
 * rather than editable fields.
 */
@Builder(toBuilder = true)
@Getter
public class MerchantRowResponse {
    private final Long id;
    private final String legalName;
    private final String tradingName;
    private final String registrationNumber;
    private final String organisationType;
    private final String email;
    private final String phoneNumber;
    private final String countryCode;
    private final String countryName;
    private final String merchantCode;
    private final String status;
    private final String statusDescription;
    private final String kybStatus;
    private final String kybStatusDescription;
    private final String stage;
    private final String effectiveStatus;
    private final List<MerchantFeatureResponse> features;
    private final long documentCount;
    /** Documents still {@code UPLOADED}: waiting for a reviewer. */
    private final long documentsAwaitingReview;
    /** Live people linked to the merchant (directors, owners, contacts). */
    private final long peopleCount;
    /** Live merchant portal users. */
    private final long userCount;
    /** Who captured the merchant, from its {@code MERCHANT_CREATED} audit row. */
    private final MerchantProfileResponse.Actor createdBy;
    private final Instant createdAt;
    private final Instant updatedAt;
}

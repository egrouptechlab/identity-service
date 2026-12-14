package com.stride.identity.merchant.dto;

import lombok.Builder;
import lombok.Value;

/**
 * The merchant as Identity sends it to Collection, Payout and Finance, for both create and update. Each
 * service ignores the fields it doesn't keep. {@code identityStatus} is {@code PENDING} until KYB is
 * approved, then {@code ACTIVE}.
 */
@Value
@Builder
public class MerchantSyncRequest {
    Long organisationId;
    String tradingName;
    String email;
    Long countryId;
    String countryCode;
    String currencyCode;
    String identityStatus;
}

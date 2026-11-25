package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import java.time.Instant;
import java.util.List;

/** A row returned by the merchant list and board endpoints. */
@Builder(toBuilder = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record MerchantRowResponse(
        Long id,
        String legalName,
        String tradingName,
        String registrationNumber,
        String countryCode,
        String merchantCode,
        String status,
        String kybStatus,
        String stage,
        String effectiveStatus,
        List<MerchantFeatureResponse> features,
        long documentCount,
        Instant createdAt,
        Instant updatedAt) {
}

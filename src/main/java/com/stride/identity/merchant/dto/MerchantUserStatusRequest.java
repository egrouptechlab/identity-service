package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;

/** {@code POST /merchants/{id}/users/{linkId}/status}: SUSPEND or REACTIVATE. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record MerchantUserStatusRequest(@NotBlank String action, String reason) {
}

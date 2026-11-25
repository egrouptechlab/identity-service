package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;

/** {@code POST /merchants/{id}/api-clients/{clientId}/status}: SUSPEND, REACTIVATE or REVOKE. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ApiClientStatusRequest(@NotBlank String action, String reason) {
}

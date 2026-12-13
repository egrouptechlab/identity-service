package com.stride.identity.merchant.dto;

import jakarta.validation.constraints.NotBlank;

/** {@code POST /merchants/{id}/api-clients/{clientId}/status}: SUSPEND, REACTIVATE or REVOKE. */
public record ApiClientStatusRequest(@NotBlank String action, String reason) {
}

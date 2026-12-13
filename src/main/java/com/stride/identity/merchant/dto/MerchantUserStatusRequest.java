package com.stride.identity.merchant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/** {@code POST /merchants/{id}/users/{linkId}/status}: SUSPEND or REACTIVATE. */
public record MerchantUserStatusRequest(@NotBlank String action, String reason, @NotNull Instant updatedAt) {
}

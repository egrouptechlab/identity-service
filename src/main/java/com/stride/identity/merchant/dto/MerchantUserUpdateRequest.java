package com.stride.identity.merchant.dto;

import java.util.List;
import java.time.Instant;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code PATCH /merchants/{id}/users/{linkId}}: only the fields sent change. */
public record MerchantUserUpdateRequest(List<String> roles, @Size(max = 80) String jobTitle,
                                        @NotNull Instant updatedAt) {
}

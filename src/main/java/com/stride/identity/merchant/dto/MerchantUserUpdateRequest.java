package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/** {@code PATCH /merchants/{id}/users/{linkId}}: only the fields sent change. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record MerchantUserUpdateRequest(List<String> roles, String jobTitle) {
}

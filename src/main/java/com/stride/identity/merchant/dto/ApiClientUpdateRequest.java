package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/** {@code PATCH /merchants/{id}/api-clients/{clientId}}: only the fields sent change. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ApiClientUpdateRequest(String name, List<String> allowedIps, Integer accessTokenTtlSeconds, List<String> roles) {
}

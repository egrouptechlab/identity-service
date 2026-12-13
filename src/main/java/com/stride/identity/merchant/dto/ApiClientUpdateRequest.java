package com.stride.identity.merchant.dto;

import java.util.List;

/** {@code PATCH /merchants/{id}/api-clients/{clientId}}: only the fields sent change. */
public record ApiClientUpdateRequest(String name, Integer accessTokenTtlSeconds, List<String> roles) {
}

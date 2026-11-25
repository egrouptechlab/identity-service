package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.Instant;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

/** One API client as the portal shows it. Never carries the secret or its hash. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Getter
@Builder
public class ApiClientResponse {
    private final Long id;
    private final String name;
    private final String environment;
    private final String clientId;
    private final List<String> allowedIps;
    private final int accessTokenTtlSeconds;
    private final List<String> roles;
    private final String status;
    private final String statusDescription;
    private final Instant previousSecretExpiresAt;
    private final Instant lastUsedAt;
    private final Instant createdAt;
    private final Instant updatedAt;
}

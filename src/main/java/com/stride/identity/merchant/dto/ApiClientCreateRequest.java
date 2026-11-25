package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** {@code POST /merchants/{id}/api-clients}. {@code access_token_ttl_seconds} defaults to an hour. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ApiClientCreateRequest(@NotBlank @Size(max = 100) String name, @NotBlank String environment,
                                     List<String> allowedIps, Integer accessTokenTtlSeconds,
                                     @NotEmpty List<String> roles) {
}

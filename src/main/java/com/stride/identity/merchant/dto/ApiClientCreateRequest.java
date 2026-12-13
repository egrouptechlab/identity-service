package com.stride.identity.merchant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** {@code POST /merchants/{id}/api-clients}. {@code access_token_ttl_seconds} defaults to an hour. */
public record ApiClientCreateRequest(@NotBlank @Size(max = 100) String name, @NotBlank String environment,
                                     Integer accessTokenTtlSeconds, @NotEmpty List<String> roles) {
}

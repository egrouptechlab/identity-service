package com.stride.identity.merchant.dto;

import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** {@code POST /merchants/{id}/api-clients}. {@code access_token_ttl_seconds} defaults to an hour. */
@Value
@Builder
@Jacksonized
public class ApiClientCreateRequest {
    @NotBlank
    @Size(max = 100)
    String name;
    @NotBlank
    String environment;
    Integer accessTokenTtlSeconds;
    @NotEmpty
    List<String> roles;
}

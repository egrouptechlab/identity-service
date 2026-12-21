package com.stride.identity.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Public client key and its one-time-displayed secret, exchanged for a short-lived access token. */
@Value
@Builder
@Jacksonized
public class ClientCredentialsRequest {
    @NotBlank
    @Size(max = 160)
    String clientKey;
    @NotBlank
    @Size(max = 256)
    String clientSecret;

    @Override
    public String toString() { return "ClientCredentialsRequest[]"; }
}

package com.stride.identity.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Public client id and its one-time-displayed secret, exchanged for a short-lived access token. */
public record ClientCredentialsRequest(
        @NotBlank @Size(max = 160) String clientId,
        @NotBlank @Size(max = 256) String clientSecret) {
    @Override
    public String toString() {
        return "ClientCredentialsRequest[]";
    }
}

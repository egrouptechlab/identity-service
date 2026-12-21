package com.stride.identity.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/**
 * The refresh token presented to {@code /identity/auth/refresh} and {@code /identity/auth/logout}.
 * {@code toString()} stays blank so a credential never reaches the logs.
 */
@Value
@Builder
@Jacksonized
public class RefreshTokenRequest {
    @NotBlank(message = "Enter your refresh token.")
    String refreshToken;

    @Override
    public String toString() { return "RefreshTokenRequest[]"; }
}

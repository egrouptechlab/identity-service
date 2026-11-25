package com.stride.onboarding.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * The refresh token presented to {@code /identity/auth/refresh} and {@code /identity/auth/logout}.
 * {@code toString()} stays blank so a credential never reaches the logs.
 */
public record RefreshTokenRequestDto(@NotBlank(message = "Enter your refresh token.") String refreshToken) {

    @Override
    public String toString() {
        return "RefreshTokenRequestDto[]";
    }
}

package com.stride.onboarding.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * The username and password for direct sign-in ({@code POST /identity/auth/login}).
 * {@code toString()} stays blank so a credential never reaches the logs.
 */
public record LoginRequestDto(
        @NotBlank(message = "Enter your username.") @Size(max = 160, message = "This value is too long.") String username,
        @NotBlank(message = "Enter your password.") @Size(max = 256, message = "This value is too long.") String password) {

    @Override
    public String toString() {
        return "LoginRequestDto[]";
    }
}

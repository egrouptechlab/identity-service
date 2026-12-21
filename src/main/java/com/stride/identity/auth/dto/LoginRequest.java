package com.stride.identity.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/**
 * The username and password for direct sign-in ({@code POST /identity/auth/login}).
 * {@code toString()} stays blank so a credential never reaches the logs.
 */
@Value
@Builder
@Jacksonized
public class LoginRequest {
    @NotBlank(message = "Enter your username.")
    @Size(max = 160, message = "This value is too long.")
    String username;
    @NotBlank(message = "Enter your password.")
    @Size(max = 256, message = "This value is too long.")
    String password;

    @Override
    public String toString() { return "LoginRequest[]"; }
}

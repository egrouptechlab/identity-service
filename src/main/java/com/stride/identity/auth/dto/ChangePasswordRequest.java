package com.stride.identity.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/**
 * {@code POST /identity/auth/change-password}. {@code toString()} stays blank so a password never
 * reaches the logs.
 */
@Value
@Builder
@Jacksonized
public class ChangePasswordRequest {
    @NotBlank
    String currentPassword;
    @NotBlank
    String newPassword;

    @Override
    public String toString() { return "ChangePasswordRequest[]"; }
}

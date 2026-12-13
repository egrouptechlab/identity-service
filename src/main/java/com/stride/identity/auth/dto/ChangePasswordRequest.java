package com.stride.identity.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * {@code POST /identity/auth/change-password}. {@code toString()} stays blank so a password never
 * reaches the logs.
 */
public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank String newPassword) {

    @Override
    public String toString() {
        return "ChangePasswordRequest[]";
    }
}

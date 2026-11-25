package com.stride.onboarding.auth.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;

/**
 * {@code POST /identity/auth/change-password}. {@code toString()} stays blank so a password never
 * reaches the logs.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ChangePasswordRequestDto(@NotBlank String currentPassword, @NotBlank String newPassword) {

    @Override
    public String toString() {
        return "ChangePasswordRequestDto[]";
    }
}

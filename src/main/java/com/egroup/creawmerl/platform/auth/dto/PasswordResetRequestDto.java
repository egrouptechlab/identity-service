package com.egroup.creawmerl.platform.auth.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Starts a password reset for an email ({@code POST /auth/password-reset/request}). */
public record PasswordResetRequestDto(@NotBlank(message = UserMessages.ENTER_EMAIL) @Email(message = UserMessages.ENTER_VALID_EMAIL) @Size(max = 160, message = UserMessages.TOO_LONG) String email) {
    @Override
    public String toString() {
        return "PasswordResetRequestDto[]";
    }
}

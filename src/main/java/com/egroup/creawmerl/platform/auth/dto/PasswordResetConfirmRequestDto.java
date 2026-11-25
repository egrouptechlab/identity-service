package com.egroup.creawmerl.platform.auth.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Sets a new password with a verified reset or invitation code ({@code POST /auth/password-reset/confirm}). */
public record PasswordResetConfirmRequestDto(@NotBlank(message = UserMessages.ENTER_EMAIL) @Email(message = UserMessages.ENTER_VALID_EMAIL) @Size(max = 160, message = UserMessages.TOO_LONG) String email,
        @NotBlank(message = UserMessages.ENTER_CODE) @Pattern(regexp = ValidationPatterns.SIX_DIGIT_CODE, message = UserMessages.ENTER_SIX_DIGIT_CODE) String code,
        @NotBlank(message = "Enter a new password.") @Size(max = 256, message = UserMessages.TOO_LONG) String newPassword) {
    @Override
    public String toString() {
        return "PasswordResetConfirmRequestDto[]";
    }
}

package com.egroup.creawmerl.platform.auth.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The username or email and password for the first sign-in step ({@code POST /auth/login}). {@code toString()} is blank so credentials never reach the logs. */
public record LoginRequestDto(@NotBlank(message = "Enter your username or email.") @Size(max = 160, message = UserMessages.TOO_LONG) String username,
        @NotBlank(message = "Enter your password.") @Size(max = 256, message = UserMessages.TOO_LONG) String password) {
    @Override
    public String toString() {
        return "LoginRequestDto[]";
    }
}

package com.egroup.creawmerl.platform.auth.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The refresh token to exchange for a new token pair ({@code POST /auth/refresh}). {@code toString()} is blank so the token never reaches the logs. */
public record RefreshTokenRequestDto(@NotBlank(message = UserMessages.REQUIRED) @Size(max = 256, message = UserMessages.TOO_LONG) String refreshToken) {
    @Override
    public String toString() {
        return "RefreshTokenRequestDto[]";
    }
}

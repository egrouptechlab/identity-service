package com.egroup.creawmerl.platform.auth.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * A third-party system's client key and secret ({@code POST /auth/client-token}). {@code toString()} is blank so
 * the secret never reaches the logs.
 */
public record ClientTokenRequestDto(@NotBlank(message = "Enter the client key.") @Size(max = 64, message = UserMessages.TOO_LONG) String clientKey,
        @NotBlank(message = "Enter the client secret.") @Size(max = 256, message = UserMessages.TOO_LONG) String clientSecret) {
    @Override
    public String toString() {
        return "ClientTokenRequestDto[]";
    }
}

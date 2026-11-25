package com.egroup.creawmerl.platform.auth.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Which session to end on sign-out ({@code POST /auth/logout}): the one the refresh token belongs to, or every session when {@code allDevices} is true. */
public record LogoutRequestDto(@NotBlank(message = UserMessages.REQUIRED) @Size(max = 256, message = UserMessages.TOO_LONG) String refreshToken, Boolean allDevices) {
    @Override
    public String toString() {
        return "LogoutRequestDto[allDevices=%s]".formatted(allDevices);
    }
}

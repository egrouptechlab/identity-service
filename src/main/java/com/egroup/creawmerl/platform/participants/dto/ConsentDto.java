package com.egroup.creawmerl.platform.participants.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** The participant's consent as the app captured it; {@code captured} must be {@code true} to register. */
public record ConsentDto(@NotNull(message = UserMessages.REQUIRED) Boolean captured, Instant capturedAt) {
}

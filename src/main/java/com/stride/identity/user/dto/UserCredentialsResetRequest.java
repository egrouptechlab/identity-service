package com.stride.identity.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Body of {@code POST /users/{id}/reset-credentials}: why the password is being reset, and the {@code updatedAt} the caller loaded. */
@Value
@Builder
@Jacksonized
public class UserCredentialsResetRequest {
    @NotBlank
    String reason;
    @NotNull
    Instant updatedAt;
}

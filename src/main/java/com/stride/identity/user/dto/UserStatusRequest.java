package com.stride.identity.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Body of {@code POST /users/{id}/status}: {@code ACTIVE} or {@code SUSPENDED}, with a reason. */
@Value
@Builder
@Jacksonized
public class UserStatusRequest {
    @NotBlank
    String status;
    @NotBlank
    String reason;
    @NotNull
    Instant updatedAt;
}

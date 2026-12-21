package com.stride.identity.user.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Body of {@code POST /users/{id}/channel-access}: {@code BACK_OFFICE} set to {@code ACTIVE} or {@code BLOCKED}, with a reason. */
@Value
@Builder
@Jacksonized
public class UserChannelAccessRequest {
    @NotBlank
    String channel;
    @NotBlank
    String status;
    @NotBlank
    String reason;
}

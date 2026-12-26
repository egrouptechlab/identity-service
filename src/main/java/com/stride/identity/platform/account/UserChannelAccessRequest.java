package com.stride.identity.platform.account;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/**
 * Body of a channel-access change: a channel ({@code BACK_OFFICE} or {@code MERCHANT_PORTAL}) set
 * to {@code ACTIVE} or {@code BLOCKED}, with a reason. Lives in {@code platform.account} (not a
 * feature module's {@code dto} package) because both the {@code user} and {@code merchant}
 * modules send it, and feature modules may not depend on each other.
 */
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

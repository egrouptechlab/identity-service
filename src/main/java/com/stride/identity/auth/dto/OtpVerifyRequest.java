package com.stride.identity.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/**
 * The challenge id and 6-digit code submitted to {@code /identity/auth/otp/verify}.
 * {@code toString()} stays blank so a code never reaches the logs.
 */
@Value
@Builder
@Jacksonized
public class OtpVerifyRequest {
    /** A challenge id as issued by login: a UUID. */
    public static final String CHALLENGE_ID_PATTERN = "^[0-9a-fA-F-]{36}$";
    public static final String CHALLENGE_NOT_VALID = "This sign-in is not valid. Sign in again.";
    /** A sign-in code, shared by request validation and the {@code stride.auth.fixed-code} startup check. */
    public static final String CODE_PATTERN = "^\\d{6}$";

    @NotBlank(message = CHALLENGE_NOT_VALID) @Pattern(regexp = CHALLENGE_ID_PATTERN, message = CHALLENGE_NOT_VALID) String challengeId;
    @NotBlank(message = "Enter the code.") @Pattern(regexp = CODE_PATTERN, message = "Enter the 6-digit code.") String code;

    @Override public String toString() { return "OtpVerifyRequest[]"; }
}

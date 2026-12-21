package com.stride.identity.auth.dto;

import static com.stride.identity.auth.dto.OtpVerifyRequest.CHALLENGE_ID_PATTERN;
import static com.stride.identity.auth.dto.OtpVerifyRequest.CHALLENGE_NOT_VALID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** The challenge whose sign-in code is sent again by {@code /identity/auth/otp/resend}. */
@Value
@Builder
@Jacksonized
public class OtpResendRequest {
    @NotBlank(message = CHALLENGE_NOT_VALID)
    @Pattern(regexp = CHALLENGE_ID_PATTERN, message = CHALLENGE_NOT_VALID)
    String challengeId;
}

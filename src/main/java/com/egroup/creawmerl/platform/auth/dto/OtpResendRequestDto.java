package com.egroup.creawmerl.platform.auth.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Asks for a new sign-in code for an open challenge ({@code POST /auth/otp/resend}). */
public record OtpResendRequestDto(@NotBlank(message = UserMessages.REQUIRED) @Pattern(regexp = ValidationPatterns.UUID, message = UserMessages.NOT_A_VALID_CHALLENGE) String challengeId) {
}

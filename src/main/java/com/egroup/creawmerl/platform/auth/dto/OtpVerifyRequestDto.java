package com.egroup.creawmerl.platform.auth.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** The second sign-in step ({@code POST /auth/otp/verify}): the challenge and the 6-digit code sent for it. */
public record OtpVerifyRequestDto(@NotBlank(message = UserMessages.REQUIRED) @Pattern(regexp = ValidationPatterns.UUID, message = UserMessages.NOT_A_VALID_CHALLENGE) String challengeId,
        @NotBlank(message = UserMessages.ENTER_CODE) @Pattern(regexp = ValidationPatterns.SIX_DIGIT_CODE, message = UserMessages.ENTER_SIX_DIGIT_CODE) String code) {
    @Override
    public String toString() {
        return "OtpVerifyRequestDto[]";
    }
}

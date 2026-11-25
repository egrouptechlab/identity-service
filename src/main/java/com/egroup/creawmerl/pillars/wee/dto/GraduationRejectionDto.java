package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** {@code POST /pillars/wee/graduations/:id/reject}: why, kept in {@code rejection_reason}. */
public record GraduationRejectionDto(
        @NotNull(message = "Give a reason.") @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = "Give a reason.")
        @Size(max = 255, message = UserMessages.AT_MOST_MAX_CHARACTERS) String reason) {
}

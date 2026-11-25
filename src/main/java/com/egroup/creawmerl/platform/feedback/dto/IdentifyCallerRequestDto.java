package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Who is calling ({@code POST /channel/callers/identify}): the calling phone, and an ID or CREAW number when the
 * phone isn't enough. The ID number is checked and dropped, never stored or logged; {@code toString()} is blank.
 */
public record IdentifyCallerRequestDto(
        @NotNull(message = UserMessages.REQUIRED)
        FeedbackChannel channel,
        @NotBlank(message = UserMessages.REQUIRED)
        @Pattern(regexp = ValidationPatterns.PHONE, message = UserMessages.PHONE_FORMAT)
        String phone,
        @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = UserMessages.REQUIRED)
        @Size(max = 40, message = UserMessages.TOO_LONG)
        String idNumber) {

    @Override
    public String toString() {
        return "IdentifyCallerRequestDto[]";
    }
}

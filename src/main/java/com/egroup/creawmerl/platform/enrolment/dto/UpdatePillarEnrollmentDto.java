package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A correction of a portal enrolment ({@code PATCH /pillars/:pillar/enrolments/:id}); {@code null} leaves it unchanged. */
public record UpdatePillarEnrollmentDto(
        @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = UserMessages.REQUIRED)
        @Size(max = 120, message = UserMessages.AT_MOST_MAX_CHARACTERS) String entryCategory) {
}

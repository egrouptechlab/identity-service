package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import lombok.Builder;
import lombok.Getter;
import lombok.EqualsAndHashCode;
import lombok.extern.jackson.Jacksonized;

/**
 * An enrolment made on the portal ({@code POST /pillars/:pillar/enrolments}): a participant or, for the
 * WRO register, an organisation, never both. {@code answers} is optional.
 */
@Getter
@Builder
@EqualsAndHashCode
@Jacksonized
public class CreatePillarEnrollmentDto {
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer participantId;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer organisationId;

    @NotBlank(message = UserMessages.REQUIRED)
    @Size(max = 120, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String entryCategory;

    @Valid
    private final EnrollmentAnswersDto answers;
}

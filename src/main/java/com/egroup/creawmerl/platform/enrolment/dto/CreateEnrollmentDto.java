package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.platform.documents.dto.FieldDocumentRequestDto;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * An enrolment from the field app ({@code POST /field/participants/:id/enrolments}, mobile contract,
 * Enrolments). {@code clientId} makes a replayed request return the first enrolment; {@code answers} is the
 * shared typed intake details, validated before the enrolment service runs.
 */
@Getter
@Builder
@Jacksonized
public class CreateEnrollmentDto {

    @NotNull(message = UserMessages.REQUIRED)
    private final UUID clientId;

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer pillarId;

    @NotNull(message = UserMessages.REQUIRED)
    @Valid
    private final EnrollmentAnswersDto answers;

    private final List<@NotNull @Valid FieldDocumentRequestDto> documents;

    @NotNull(message = UserMessages.REQUIRED)
    private final Instant enrolledAt;
}

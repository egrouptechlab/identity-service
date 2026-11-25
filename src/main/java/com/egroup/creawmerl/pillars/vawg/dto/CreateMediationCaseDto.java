package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;

/** A mediation to open ({@code POST /pillars/vawg/mediation-cases}): the {@code vawg_mediation_cases} columns set on opening. */
@Getter
@Builder
@Jacksonized
public class CreateMediationCaseDto {

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer enrollmentId;

    @NotNull(message = UserMessages.REQUIRED)
    private final CaseType caseType;

    @NotNull(message = UserMessages.REQUIRED)
    private final LocalDate openedDate;

    @Size(max = 160)
    private final String mediator;

    @Size(max = 160)
    private final String respondentName;
}

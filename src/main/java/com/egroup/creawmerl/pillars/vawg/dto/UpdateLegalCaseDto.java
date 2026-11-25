package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

/**
 * A correction of an open legal case ({@code PATCH /pillars/vawg/legal-cases/:id}): {@code null} leaves a field,
 * {@code ""} clears a text. The survivor, the opening date and the server's summary can't be written here.
 */
@Getter
@Builder
@Jacksonized
public class UpdateLegalCaseDto {

    private final CaseType caseType;

    @Size(max = 160)
    private final String courtName;

    @Size(max = 160)
    private final String assignedOfficer;

    @Size(max = 80)
    private final String courtFileNumber;

    @Size(max = 80)
    private final String obNumber;

    @Size(max = 160)
    private final String counsellor;

    private final String outcomeNotes;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer advocateProfessionalId;
}

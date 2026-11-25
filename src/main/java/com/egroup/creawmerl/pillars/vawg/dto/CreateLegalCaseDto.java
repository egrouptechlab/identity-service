package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.vawg.model.CourtStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;
import java.util.UUID;

/**
 * A legal case to open, from the portal ({@code POST /pillars/vawg/legal-cases}) or the app's {@code VAWG_LEGAL}
 * form: the {@code vawg_legal_cases} columns a client sets. The court and mediation summary is the server's, except
 * {@code courtStatus: POLICE_INVESTIGATION} on opening. {@code escalatedFromMediationCaseId} (portal only) opens the
 * case from a failed mediation. The app leaves {@code openedDate} to the server and sends its {@code clientId}.
 */
@Getter
@Builder
@Jacksonized
public class CreateLegalCaseDto {

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer enrollmentId;

    @NotNull(message = UserMessages.REQUIRED)
    private final CaseType caseType;

    private final LocalDate openedDate;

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

    private final CourtStatus courtStatus;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer escalatedFromMediationCaseId;

    private final UUID clientId;
}

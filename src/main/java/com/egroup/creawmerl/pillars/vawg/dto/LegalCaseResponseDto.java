package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.vawg.model.CourtStatus;
import com.egroup.creawmerl.pillars.vawg.model.DefaultRoute;
import com.egroup.creawmerl.pillars.vawg.model.MediationCaseOutcome;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * A legal case as both channels read it: the row with its case number, its case type's route and forms flag, the
 * survivor's and advocate's names, its court sittings' counts and last date, and the mediation it escalated from.
 * {@code documents}, {@code counselling}, {@code courtSessions} and {@code mediation} (that mediation's sittings)
 * are there only when asked for with {@code include}.
 */
@Getter
@Builder
public class LegalCaseResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final String status;
    private final String caseNumber;
    private final Integer enrollmentId;
    private final Integer participantId;
    private final String participantName;
    private final CaseType caseType;
    private final DefaultRoute caseTypeRoute;
    private final boolean caseTypeRequiresForms;
    private final String courtName;
    private final String assignedOfficer;
    private final LocalDate nextCourtDate;
    private final String courtFileNumber;
    private final String obNumber;
    private final String counsellor;
    private final boolean mediationAttempted;
    private final MediationCaseOutcome mediationOutcome;
    private final CourtStatus courtStatus;
    private final LocalDate rulingDate;
    private final String outcomeNotes;
    private final Integer advocateProfessionalId;
    private final String advocateName;
    private final LocalDate openedDate;
    private final LocalDate closedDate;
    private final String clientId;
    private final int courtSessionCount;
    private final int adjournmentCount;
    private final LocalDate lastSessionDate;
    private final Integer mediationCaseId;
    private final String mediationCaseNumber;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<DocumentResponseDto> documents;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<CounsellingSessionResponseDto> counselling;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<CourtSessionResponseDto> courtSessions;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<MediationSessionResponseDto> mediation;
}

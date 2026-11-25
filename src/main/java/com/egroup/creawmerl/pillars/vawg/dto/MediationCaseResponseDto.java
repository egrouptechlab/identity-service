package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.vawg.model.DefaultRoute;
import com.egroup.creawmerl.pillars.vawg.model.MediationCaseOutcome;
import com.egroup.creawmerl.pillars.vawg.model.MediationStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * A mediation as it is read: the row with its case number, status, the survivor's name, its sittings' count and
 * dates ({@code nextSessionDate} is {@code null} once closed) and the case it escalated into. {@code sessions}
 * and {@code documents} are there only when asked for with {@code include}.
 */
@Getter
@Builder
public class MediationCaseResponseDto {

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
    private final LocalDate openedDate;
    private final String mediator;
    private final String respondentName;
    private final MediationStatus mediationStatus;
    private final MediationCaseOutcome outcome;
    private final String agreementTerms;
    private final LocalDate closedDate;
    private final Integer escalatedToLegalCaseId;
    private final String escalatedCaseNumber;
    private final int sessionCount;
    private final LocalDate lastSessionDate;
    private final LocalDate nextSessionDate;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<MediationSessionResponseDto> sessions;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<DocumentResponseDto> documents;
}

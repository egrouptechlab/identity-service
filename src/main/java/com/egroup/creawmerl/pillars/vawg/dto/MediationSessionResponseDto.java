package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.pillars.vawg.model.AgreementOutcome;
import com.egroup.creawmerl.pillars.vawg.model.MediationParty;
import com.egroup.creawmerl.pillars.vawg.model.MediationSessionOutcome;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** A mediation sitting as both channels read it: the row with its mediation's case number and survivor. */
@Getter
@Builder
public class MediationSessionResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final String status;
    private final Integer mediationCaseId;
    private final String caseNumber;
    private final Integer enrollmentId;
    private final Integer participantId;
    private final String participantName;
    private final Integer sessionNo;
    private final LocalDate sessionDate;
    private final MediationSessionOutcome outcome;
    private final String adjournmentReason;
    private final LocalDate nextSessionDate;
    private final String venue;
    private final String mediator;
    private final String attendedBy;
    private final Boolean respondentPresent;
    private final String notes;
    private final List<MediationParty> partiesPresent;
    private final AgreementOutcome agreementOutcome;
    private final String agreementTerms;
    private final String clientId;
}

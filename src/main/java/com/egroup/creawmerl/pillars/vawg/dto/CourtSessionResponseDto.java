package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.pillars.vawg.model.CourtSessionOutcome;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionType;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.time.LocalDate;

/** A court sitting as it is read: the row with its case's number and survivor. */
@Getter
@Builder
public class CourtSessionResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final String status;
    private final Integer legalCaseId;
    private final String caseNumber;
    private final Integer enrollmentId;
    private final Integer participantId;
    private final String participantName;
    private final Integer sessionNo;
    private final CourtSessionType sessionType;
    private final LocalDate sessionDate;
    private final CourtSessionOutcome outcome;
    private final String adjournmentReason;
    private final LocalDate nextSessionDate;
    private final String courtName;
    private final String presidingOfficer;
    private final String attendedBy;
    private final Boolean accusedPresent;
    private final String notes;
}

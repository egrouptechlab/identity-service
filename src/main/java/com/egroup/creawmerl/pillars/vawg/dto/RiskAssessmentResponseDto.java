package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.pillars.vawg.model.RiskFactor;
import com.egroup.creawmerl.pillars.vawg.model.RiskLevel;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** A risk assessment as it is read: the row with the survivor's and the assessor's names. */
@Getter
@Builder
public class RiskAssessmentResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final String status;
    private final Integer enrollmentId;
    private final Integer participantId;
    private final String participantName;
    private final String clientId;
    private final LocalDate assessmentDate;
    private final Integer assessedByUserId;
    private final Integer assessedByProfessionalId;
    private final String assessedByName;
    private final PersonKind assessedByKind;
    private final RiskLevel riskLevel;
    private final List<RiskFactor> riskFactors;
    private final boolean inImmediateDanger;
    private final Boolean safeToReturnHome;
    private final String safetyPlan;
}

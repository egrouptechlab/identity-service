package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.model.RiskFactor;
import com.egroup.creawmerl.pillars.vawg.model.RiskLevel;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A risk assessment from the app's {@code VAWG_RISK_ASSESSMENT} form: the {@code vawg_risk_assessments} columns
 * a client sets. Exactly one assessor (a staff member, a partner professional, or a typed name).
 */
@Getter
@Builder
@Jacksonized
public class CreateRiskAssessmentDto {

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer enrollmentId;

    @NotNull(message = UserMessages.REQUIRED)
    private final UUID clientId;

    @NotNull(message = UserMessages.REQUIRED)
    private final LocalDate assessmentDate;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer assessedByUserId;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer assessedByProfessionalId;

    @Size(max = 160)
    private final String assessedByName;

    @NotNull(message = UserMessages.REQUIRED)
    private final RiskLevel riskLevel;

    @NotEmpty(message = UserMessages.REQUIRED)
    private final List<@NotNull RiskFactor> riskFactors;

    private final Boolean inImmediateDanger;
    private final Boolean safeToReturnHome;
    private final String safetyPlan;
}

package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.pillars.vawg.model.RiskFactor;
import com.egroup.creawmerl.pillars.vawg.model.RiskLevel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;
import java.util.List;

/** The answers of the app's {@code VAWG_RISK_ASSESSMENT} form. */
@Getter
@Builder
@Jacksonized
public class RiskAssessmentAnswersDto {

    @NotNull
    private final LocalDate assessmentDate;

    @NotNull
    @Valid
    private final PersonPickDto assessedBy;

    @NotNull
    private final RiskLevel riskLevel;

    @NotEmpty
    private final List<@NotNull RiskFactor> riskFactors;

    private final Boolean inImmediateDanger;
    private final Boolean safeToReturnHome;
    private final String safetyPlan;
}

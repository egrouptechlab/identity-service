package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import jakarta.validation.constraints.Size;

/** A correction of an open mediation ({@code PATCH /pillars/vawg/mediation-cases/:id}): {@code null} leaves a field, {@code ""} clears a name. */
public record UpdateMediationCaseDto(CaseType caseType, @Size(max = 160) String mediator, @Size(max = 160) String respondentName) {
}

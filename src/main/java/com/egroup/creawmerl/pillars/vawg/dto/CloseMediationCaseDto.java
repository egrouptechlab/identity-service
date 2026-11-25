package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.model.MediationCaseOutcome;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Closing a mediation ({@code POST /pillars/vawg/mediation-cases/:id/close}): the outcome and the date together.
 * {@code RESOLVED} needs the agreement's terms, and no other outcome may carry them; {@code ESCALATED} comes only
 * from opening a legal case.
 */
public record CloseMediationCaseDto(@NotNull(message = UserMessages.REQUIRED) MediationCaseOutcome outcome,
                                    @NotNull(message = UserMessages.REQUIRED) LocalDate closedDate,
                                    String agreementTerms) {
}

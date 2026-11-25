package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.pillars.vawg.model.AgreementOutcome;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.vawg.model.MediationParty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;
import java.util.List;

/**
 * The answers of the app's {@code VAWG_MEDIATION_SESSION} form. {@code outcome} is the agreement outcome
 * ({@code MEDIATION_OUTCOME}) and {@code followUpDate} the next sitting's date; {@code caseType} is needed
 * only when this sitting opens the mediation.
 */
@Getter
@Builder
@Jacksonized
public class MediationSessionAnswersDto {

    @NotNull
    private final LocalDate sessionDate;

    @NotNull
    @Valid
    private final PersonPickDto mediator;

    private final List<@NotNull MediationParty> partiesPresent;

    @Size(max = 160)
    private final String venue;

    @NotNull
    private final AgreementOutcome outcome;

    private final String agreementTerms;
    private final LocalDate followUpDate;
    private final CaseType caseType;
}

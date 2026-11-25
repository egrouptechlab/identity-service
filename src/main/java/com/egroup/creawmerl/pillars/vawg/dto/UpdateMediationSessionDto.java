package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.pillars.vawg.model.AgreementOutcome;
import com.egroup.creawmerl.pillars.vawg.model.MediationParty;
import com.egroup.creawmerl.pillars.vawg.model.MediationSessionOutcome;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;
import java.util.List;

/**
 * A correction of a mediation sitting ({@code PATCH /pillars/vawg/mediation-sessions/:id}): the create fields
 * except the mediation and {@code clientId}. {@code null} leaves a field, {@code ""} clears a text.
 */
@Getter
@Builder
@Jacksonized
public class UpdateMediationSessionDto {

    private final LocalDate sessionDate;
    private final MediationSessionOutcome outcome;

    @Size(max = 255)
    private final String adjournmentReason;

    private final LocalDate nextSessionDate;

    @Size(max = 160)
    private final String venue;

    @Size(max = 160)
    private final String mediator;

    @Size(max = 160)
    private final String attendedBy;

    private final Boolean respondentPresent;
    private final String notes;
    private final List<@NotNull MediationParty> partiesPresent;
    private final AgreementOutcome agreementOutcome;
    private final String agreementTerms;
}

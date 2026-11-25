package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.model.AgreementOutcome;
import com.egroup.creawmerl.pillars.vawg.model.MediationParty;
import com.egroup.creawmerl.pillars.vawg.model.MediationSessionOutcome;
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
 * A mediation sitting to log, from the portal ({@code POST /pillars/vawg/mediation-sessions}) or the app's
 * {@code VAWG_MEDIATION_SESSION} form: the {@code vawg_mediation_sessions} columns a client sets. The app finds
 * its mediation from the enrolment, so it leaves {@code mediationCaseId} and {@code outcome} to the server and
 * sends who was present, what was agreed and its {@code clientId}.
 */
@Getter
@Builder
@Jacksonized
public class CreateMediationSessionDto {

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer mediationCaseId;

    @NotNull(message = UserMessages.REQUIRED)
    private final LocalDate sessionDate;

    @NotNull(message = UserMessages.REQUIRED)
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
    private final UUID clientId;
}

package com.egroup.creawmerl.pillars.vawg.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.UUID;

/** A field capture of the app's {@code VAWG_RISK_ASSESSMENT} form: its answers, the app's {@code clientId} and when it happened. */
@Getter
@Builder
@Jacksonized
public class RiskAssessmentRequestDto {

    @NotNull
    private final UUID clientId;

    @NotNull
    @Valid
    private final RiskAssessmentAnswersDto answers;

    @NotNull
    private final Instant occurredAt;
}

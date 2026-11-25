package com.egroup.creawmerl.pillars.vawg.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.UUID;

/** A field capture of the app's {@code VAWG_COUNSELLING_SESSION} form: its answers, the app's {@code clientId} and when it happened. */
@Getter
@Builder
@Jacksonized
public class CounsellingSessionRequestDto {

    @NotNull
    private final UUID clientId;

    @NotNull
    @Valid
    private final CounsellingSessionAnswersDto answers;

    @NotNull
    private final Instant occurredAt;
}

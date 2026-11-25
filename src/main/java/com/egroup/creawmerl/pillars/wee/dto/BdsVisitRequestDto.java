package com.egroup.creawmerl.pillars.wee.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.UUID;

/** Field capture of a participant's business development support visit. */
@Getter
@Builder
@Jacksonized
public class BdsVisitRequestDto {
    @NotNull
    private final UUID clientId;

    @NotNull
    @Valid
    private final BdsVisitAnswersDto answers;

    @NotNull
    private final Instant occurredAt;
}

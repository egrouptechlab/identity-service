package com.egroup.creawmerl.pillars.wee.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

/** Field capture of a training placement with its offline identity and device time. */
@Data
public class TrainingPlacementRequestDto {
    @NotNull
    private UUID clientId;

    @NotNull
    @Valid
    private TrainingPlacementAnswersDto answers;

    @NotNull
    private Instant occurredAt;
}

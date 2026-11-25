package com.egroup.creawmerl.pillars.wee.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

/** Field capture of weekly training attendance. */
@Data
public class TrainingAttendanceRequestDto {
    @NotNull
    private UUID clientId;

    @NotNull
    @Valid
    private TrainingAttendanceAnswersDto answers;

    @NotNull
    private Instant occurredAt;
}

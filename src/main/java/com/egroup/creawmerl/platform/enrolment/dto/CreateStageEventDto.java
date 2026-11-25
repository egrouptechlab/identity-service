package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.platform.enrolment.model.StageEventType;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.UUID;

/**
 * A stage event from the field app ({@code NewStageEvent}, mobile contract, Stage moves). {@code stageCode}
 * goes with {@code SKIP}, {@code UNDO_SKIP} and {@code CLOSE_STAGE}, {@code pathCode} with {@code ADD_PATH},
 * and {@code outcomeCode} with {@code CLOSE_STAGE}. The app never sends {@code ADVANCE}.
 */
@Getter
@Builder
@Jacksonized
public class CreateStageEventDto {

    @NotNull(message = UserMessages.REQUIRED)
    private final UUID clientId;

    @NotNull(message = UserMessages.REQUIRED)
    private final StageEventType type;

    private final String stageCode;
    private final String pathCode;
    private final String outcomeCode;
    private final String notes;

    @NotNull(message = UserMessages.REQUIRED)
    private final Instant occurredAt;
}

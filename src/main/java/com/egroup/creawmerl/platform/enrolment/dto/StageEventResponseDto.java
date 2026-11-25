package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.platform.enrolment.model.StageEventStatus;
import com.egroup.creawmerl.platform.enrolment.model.StageEventType;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/** One stage event as the field app reads it ({@code StageEvent}): the event sent, plus who recorded it and the portal's review. */
@Getter
@Builder
public class StageEventResponseDto {

    private final Integer id;
    private final String clientId;
    private final StageEventType type;
    private final String stageCode;
    private final String pathCode;
    private final String outcomeCode;
    private final String notes;
    private final Instant occurredAt;
    private final RecordedByDto recordedBy;
    private final StageEventStatus status;
}

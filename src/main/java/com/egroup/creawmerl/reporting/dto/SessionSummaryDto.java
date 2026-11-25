package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class SessionSummaryDto {
    private final long sessionsHeld;
    private final long peopleReached;
    private final long topicsCovered;
    private final long topicsPlanned;
    private final long activeTypes;
}

package com.egroup.creawmerl.platform.programmes.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

/** A pillar's sessions in a period: how many, how many people attended, and the curriculum they covered. */
@Getter
@Builder
public class SessionMetricsDto {
    private final long sessionsHeld;
    private final long peopleReached;
    private final List<SessionCoverageDto> coverage;
}

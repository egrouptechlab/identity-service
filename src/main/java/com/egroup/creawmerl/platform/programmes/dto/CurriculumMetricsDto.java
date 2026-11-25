package com.egroup.creawmerl.platform.programmes.dto;

import lombok.Builder;
import lombok.Getter;

/**
 * Participants by how many planned topics they have attended: none, some or all. {@code behind} are those in
 * progress who have attended nothing in the last 30 days.
 */
@Getter
@Builder
public class CurriculumMetricsDto {
    private final long participants;
    private final long notStarted;
    private final long inProgress;
    private final long completed;
    private final long behind;
}

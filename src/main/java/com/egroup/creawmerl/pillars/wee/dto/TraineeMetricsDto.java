package com.egroup.creawmerl.pillars.wee.dto;

import lombok.Builder;
import lombok.Getter;

/** Training placement counts of a set of live enrolments, for the pillar summary. */
@Getter
@Builder
public class TraineeMetricsDto {
    private final long enrolled;
    private final long completed;
    private final long droppedOut;
    /** Completed placements now employed or self-employed. */
    private final long inWork;
    /** Enrolments with an {@code ongoing} placement. */
    private final long inTraining;
}

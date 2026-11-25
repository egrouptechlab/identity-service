package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class TraineesCardDto {
    private final long enrolled;
    private final long completed;
    private final long droppedOut;
    /** Rounded percentage; null when none has finished. */
    private final Integer completionRate;
    private final long inWork;
    /** Rounded percentage; null when none has completed. */
    private final Integer inWorkRate;
}

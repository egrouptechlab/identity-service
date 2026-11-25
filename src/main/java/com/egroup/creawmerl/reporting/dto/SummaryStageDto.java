package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

/** A pipeline stage and the live enrolments at that exact stage. */
@Getter
@Builder
public class SummaryStageDto {
    private final Integer id;
    private final int stepNo;
    private final String name;
    private final long count;
}

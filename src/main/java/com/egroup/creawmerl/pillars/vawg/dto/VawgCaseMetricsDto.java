package com.egroup.creawmerl.pillars.vawg.dto;

import lombok.Builder;
import lombok.Getter;

/** VAWG case counts of a set of live enrolments, for the pillar summary. */
@Getter
@Builder
public class VawgCaseMetricsDto {
    private final long openCases;
    private final long concluded;
    private final long counsellingSessions;
    private final long counsellingThisQuarter;
    private final long openMediations;
    private final long mediationsResolvedThisQuarter;
}

package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

/** One pillar page: its header, pipeline, enrolments, projects and headline cards (portal contract, pillar summary). */
@Getter
@Builder
public class PillarSummaryResponseDto {
    private final SummaryPillarDto pillar;
    /** Null when the pillar has no active pipeline. */
    private final SummaryPipelineDto pipeline;
    private final SummaryEnrollmentsDto enrollments;
    private final List<ProjectCardDto> projects;
    private final SummaryCardsDto cards;
}

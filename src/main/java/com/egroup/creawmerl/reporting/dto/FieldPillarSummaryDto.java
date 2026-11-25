package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

/** The numbers on the field app's pillar Home screen (mobile contract, Pillar home summary). */
@Getter
@Builder
public class FieldPillarSummaryDto {
    private final Integer pillarId;
    private final List<PillarMetricDto> metrics;
}

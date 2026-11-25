package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class VawgCardDto {
    private final long survivors;
    private final long openCases;
    private final long concluded;
    private final long counsellingSessions;
    private final long counsellingThisQuarter;
    private final long openMediations;
    private final long mediationsResolvedThisQuarter;
}

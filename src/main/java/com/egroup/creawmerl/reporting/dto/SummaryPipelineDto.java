package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class SummaryPipelineDto {
    private final Integer id;
    private final String name;
    private final List<SummaryStageDto> stages;
}

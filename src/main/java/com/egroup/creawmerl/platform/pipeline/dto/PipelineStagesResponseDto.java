package com.egroup.creawmerl.platform.pipeline.dto;

import java.util.List;

/** A pipeline as other modules read it: its id, name, pillar and version, with its active stages in step order. */
public record PipelineStagesResponseDto(Integer pipelineId, String name, Integer pillarId, int version, List<StageResponseDto> stages) {
}

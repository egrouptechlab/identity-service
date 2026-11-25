package com.egroup.creawmerl.platform.pipeline.mapper;

import com.egroup.creawmerl.platform.pipeline.dto.PipelineDefinitionResponseDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageDefinitionResponseDto;
import com.egroup.creawmerl.platform.pipeline.model.PipelineDefinition;
import org.springframework.stereotype.Component;

import java.util.List;

/** Converts {@code pipeline_definition} rows to DTOs. */
@Component
public class PipelineDefinitionMapper {

    /** {@code stages} is {@code null} when they weren't asked for, so the field is left out. */
    public PipelineDefinitionResponseDto toDto(final PipelineDefinition pipeline, final List<StageDefinitionResponseDto> stages) {
        return PipelineDefinitionResponseDto.builder()
                .id(pipeline.getId())
                .createdAt(pipeline.getCreatedAt())
                .updatedAt(pipeline.getUpdatedAt())
                .status(pipeline.getStatus())
                .statusDescription(pipeline.getStatusDescription())
                .deleted(pipeline.isDeleted())
                .pillarId(pipeline.getPillarId())
                .name(pipeline.getName())
                .version(pipeline.getVersion())
                .stages(stages)
                .build();
    }
}

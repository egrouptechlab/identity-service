package com.egroup.creawmerl.platform.pipeline.mapper;

import com.egroup.creawmerl.platform.pipeline.dto.StageDefinitionResponseDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.model.StageDefinition;
import org.springframework.stereotype.Component;

/** Converts {@code stage_definition} rows to the full admin DTO and to the short form clients pick from. */
@Component
public class StageDefinitionMapper {

    public StageDefinitionResponseDto toDto(final StageDefinition stage) {
        return StageDefinitionResponseDto.builder()
                .id(stage.getId())
                .createdAt(stage.getCreatedAt())
                .updatedAt(stage.getUpdatedAt())
                .status(stage.getStatus())
                .statusDescription(stage.getStatusDescription())
                .deleted(stage.isDeleted())
                .pipelineId(stage.getPipelineId())
                .stepNo(stage.getStepNo())
                .name(stage.getName())
                .code(stage.getCode())
                .optional(stage.isOptional())
                .description(stage.getDescription())
                .triggerDescription(stage.getTriggerDescription())
                .keyActivities(stage.getKeyActivities())
                .documentsNeeded(stage.getDocumentsNeeded())
                .systemTool(stage.getSystemTool())
                .typicalDuration(stage.getTypicalDuration())
                .completionCriteria(stage.getCompletionCriteria())
                .leadsToPillarId(stage.getLeadsToPillarId())
                .build();
    }

    /** A stage as clients pick and show it, in {@code /references} and the stage engine. */
    public StageResponseDto toStageDto(final StageDefinition stage) {
        return StageResponseDto.builder()
                .id(stage.getId())
                .code(stage.getCode())
                .name(stage.getName())
                .stepNo(stage.getStepNo())
                .optional(stage.isOptional())
                .build();
    }
}

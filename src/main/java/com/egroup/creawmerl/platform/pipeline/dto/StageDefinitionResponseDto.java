package com.egroup.creawmerl.platform.pipeline.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;

/** A {@code stage_definition} row. */
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class StageDefinitionResponseDto {

    private final Integer id;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final String status;

    private final String statusDescription;

    @JsonProperty("is_deleted")
    private final boolean deleted;

    private final Integer pipelineId;

    private final int stepNo;

    private final String name;

    private final String code;

    @JsonProperty("is_optional")
    private final boolean optional;

    private final String description;

    private final String triggerDescription;

    private final String keyActivities;

    private final String documentsNeeded;

    private final String systemTool;

    private final String typicalDuration;

    private final String completionCriteria;

    private final Integer leadsToPillarId;
}

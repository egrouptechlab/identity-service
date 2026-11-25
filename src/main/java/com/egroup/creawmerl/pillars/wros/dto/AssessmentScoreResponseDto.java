package com.egroup.creawmerl.pillars.wros.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class AssessmentScoreResponseDto {

    private final Integer id;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final String status;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final String statusDescription;

    @JsonProperty("is_deleted")
    private final boolean deleted;

    private final Integer assessmentId;

    private final Integer criterionId;

    private final Integer score;

    private final String notes;

    private final String criterionLabel;

    private final Integer criterionMax;
}

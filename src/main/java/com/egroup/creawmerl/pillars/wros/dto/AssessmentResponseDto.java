package com.egroup.creawmerl.pillars.wros.dto;

import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class AssessmentResponseDto {

    private final Integer id;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final String status;

    private final String statusDescription;

    @JsonProperty("is_deleted")
    private final boolean deleted;

    private final Integer organisationId;

    private final Integer instrumentId;

    private final Integer donorId;

    private final JsonNode respondentNames;

    private final JsonNode sectionComments;

    private final String proposedRecommendation;

    private final String overallRecommendation;

    private final Integer recordedBy;

    private final String organisationName;

    private final String organisationDueDiligence;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<AssessmentScoreResponseDto> scores;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<AssessmentCheckResponseDto> checks;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<DocumentResponseDto> documents;
}

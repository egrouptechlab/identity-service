package com.egroup.creawmerl.platform.programmes.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;
import java.time.Instant;
import java.time.LocalDate;

@Getter
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class ActivitySessionResponseDto {
    private final Integer id;
    private final Integer pillarId;
    private final Integer enrollmentId;
    private final Integer groupId;
    private final Integer activityTypeId;
    private final String activityTypeName;
    private final Integer activityTopicId;
    private final String activityTopicName;
    private final String topic;
    private final LocalDate sessionDate;
    private final String venue;
    private final Integer facilitatorUserId;
    private final Integer facilitatorProfessionalId;
    private final String facilitatorName;
    private final String facilitatorKind;
    private final String notes;
    private final String trainingModuleCode;
    private final String trainingTopicCode;
    private final String durationCode;
    private final Boolean referralsMade;
    private final long attendeeCount;
    private final String status;
    private final String statusDescription;
    @JsonProperty("is_deleted") private final boolean deleted;
    private final Instant createdAt;
    private final Instant updatedAt;
}

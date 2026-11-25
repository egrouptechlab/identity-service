package com.egroup.creawmerl.pillars.wros.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateAssessmentScoreDto(
        @NotNull(message = UserMessages.VALUE_REQUIRED) @Positive(message = UserMessages.NOT_A_VALID_ID) Integer assessmentId,
        @NotNull(message = UserMessages.VALUE_REQUIRED) @Positive(message = UserMessages.NOT_A_VALID_ID) Integer criterionId,
        @NotNull(message = UserMessages.VALUE_REQUIRED) Integer score) {
}

package com.egroup.creawmerl.pillars.wros.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateAssessmentDto(
        @NotNull(message = UserMessages.VALUE_REQUIRED) @Positive(message = UserMessages.NOT_A_VALID_ID) Integer organisationId,
        @NotNull(message = UserMessages.VALUE_REQUIRED) @Positive(message = UserMessages.NOT_A_VALID_ID) Integer instrumentId,
        @Valid AssessmentSectionCommentsDto sectionComments,
        @Pattern(regexp = "award|capacity_support|defer|decline", message = "Choose a valid recommendation.")
        String proposedRecommendation) {
}

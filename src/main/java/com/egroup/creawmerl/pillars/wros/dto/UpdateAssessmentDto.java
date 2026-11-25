package com.egroup.creawmerl.pillars.wros.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Pattern;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record UpdateAssessmentDto(
        @Pattern(regexp = "award|capacity_support|defer|decline", message = "Choose a valid recommendation.")
        String proposedRecommendation,
        @Pattern(regexp = "award|capacity_support|defer|decline", message = "Choose a valid recommendation.")
        String overallRecommendation) {
}

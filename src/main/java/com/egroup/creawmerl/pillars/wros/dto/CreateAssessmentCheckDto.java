package com.egroup.creawmerl.pillars.wros.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateAssessmentCheckDto(
        @NotNull(message = UserMessages.VALUE_REQUIRED) @Positive(message = UserMessages.NOT_A_VALID_ID) Integer assessmentId,
        @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = UserMessages.VALUE_REQUIRED) @Size(max = 160) String documentName,
        @Pattern(regexp = "not_obtained") String documentCheckStatus) {
}

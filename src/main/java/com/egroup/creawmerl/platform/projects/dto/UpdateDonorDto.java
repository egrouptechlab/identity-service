package com.egroup.creawmerl.platform.projects.dto;

import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * PATCH {@code /donors/:id}: a field left out is unchanged; an empty string clears an
 * optional text field.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record UpdateDonorDto(@Pattern(regexp = ValidationPatterns.NOT_BLANK, message = UserMessages.NAME_NOT_EMPTY) @Size(max = 160, message = UserMessages.AT_MOST_MAX_CHARACTERS) String name,
        String notes,
        RecordStatus status,
        @JsonAlias("statusDescription") @Size(max = 255, message = UserMessages.AT_MOST_MAX_CHARACTERS) String statusDescription) {
}

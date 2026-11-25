package com.egroup.creawmerl.platform.location.dto;

import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * PATCH {@code /sub-counties/:id}: a field left out is unchanged; an empty string clears an
 * optional text field. The {@code county_id} is fixed after create: sending a different one is refused.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record UpdateSubCountyDto(@Pattern(regexp = ValidationPatterns.NOT_BLANK, message = UserMessages.NAME_NOT_EMPTY) @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS) String name,
        @Positive(message = UserMessages.NOT_A_VALID_ID) Integer countyId,
        RecordStatus status,
        @Size(max = 255, message = UserMessages.AT_MOST_MAX_CHARACTERS) String statusDescription) {
}

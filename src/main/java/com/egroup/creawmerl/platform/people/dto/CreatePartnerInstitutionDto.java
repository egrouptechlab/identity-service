package com.egroup.creawmerl.platform.people.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** POST {@code /partner-institutions}: the writable columns. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreatePartnerInstitutionDto(@NotBlank(message = UserMessages.NAME_REQUIRED) @Size(max = 160, message = UserMessages.AT_MOST_MAX_CHARACTERS) String name,
        @NotBlank(message = UserMessages.REQUIRED) @Pattern(regexp = ValidationPatterns.UPPER_SNAKE_CODE, message = "Use an institution type code, such as COURT.") @Size(max = 30, message = UserMessages.AT_MOST_MAX_CHARACTERS) String institutionType,
        @Positive(message = UserMessages.NOT_A_VALID_ID) Integer countyId,
        @Size(max = 255, message = UserMessages.AT_MOST_MAX_CHARACTERS) String contactDetails) {
}

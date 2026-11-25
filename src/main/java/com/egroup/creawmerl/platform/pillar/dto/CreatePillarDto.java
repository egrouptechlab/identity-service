package com.egroup.creawmerl.platform.pillar.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** POST {@code /pillars}: the writable columns. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreatePillarDto(@NotBlank(message = UserMessages.CODE_REQUIRED) @Size(max = 20, message = UserMessages.AT_MOST_MAX_CHARACTERS) @Pattern(regexp = ValidationPatterns.UPPER_SNAKE_CODE, message = UserMessages.UPPER_SNAKE_CASE_FORMAT) String code,
        @NotBlank(message = UserMessages.NAME_REQUIRED) @Size(max = 120, message = UserMessages.AT_MOST_MAX_CHARACTERS) String name,
        String focusDescription,
        @Positive(message = UserMessages.NOT_A_VALID_ID) Integer leadUserId) {
}

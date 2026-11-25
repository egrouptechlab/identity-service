package com.egroup.creawmerl.platform.programmes.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** POST {@code /activity-types}: the writable columns. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateActivityTypeDto(@NotBlank(message = UserMessages.NAME_REQUIRED) @Size(max = 120, message = UserMessages.AT_MOST_MAX_CHARACTERS) String name,
        @NotNull(message = "Choose a pillar.") @Positive(message = UserMessages.NOT_A_VALID_ID) Integer pillarId,
        String description) {
}

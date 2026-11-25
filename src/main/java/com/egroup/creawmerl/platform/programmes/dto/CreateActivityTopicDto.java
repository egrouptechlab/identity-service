package com.egroup.creawmerl.platform.programmes.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** POST {@code /activity-topics}: the writable columns. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateActivityTopicDto(@NotNull(message = "Choose an activity type.") @Positive(message = UserMessages.NOT_A_VALID_ID) Integer activityTypeId,
        @NotBlank(message = UserMessages.NAME_REQUIRED) @Size(max = 160, message = UserMessages.AT_MOST_MAX_CHARACTERS) String name,
        String description,
        @NotNull(message = UserMessages.REQUIRED) @Min(value = 1, message = "Use 1 or more.") Integer sequenceNo) {
}

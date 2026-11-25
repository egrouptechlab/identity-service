package com.egroup.creawmerl.platform.location.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST {@code /counties}: the writable columns. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateCountyDto(@NotBlank(message = UserMessages.NAME_REQUIRED) @Size(max = 60, message = UserMessages.AT_MOST_MAX_CHARACTERS) String name) {
}

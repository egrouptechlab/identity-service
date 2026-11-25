package com.egroup.creawmerl.platform.usermanagement.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** POST {@code /admin/permissions} body. {@code code} and {@code module} are fixed once created. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreatePermissionDto(@NotBlank(message = UserMessages.CODE_REQUIRED) @Size(max = 60, message = UserMessages.AT_MOST_MAX_CHARACTERS) @Pattern(regexp = ValidationPatterns.UPPER_SNAKE_CODE, message = UserMessages.UPPER_SNAKE_CASE_FORMAT) String code,
        @NotBlank(message = "Module is required.") @Size(max = 40, message = UserMessages.AT_MOST_MAX_CHARACTERS) @Pattern(regexp = ValidationPatterns.UPPER_SNAKE_CODE, message = UserMessages.UPPER_SNAKE_CASE_FORMAT) String module,
        @NotBlank(message = UserMessages.NAME_REQUIRED) @Size(max = 160, message = UserMessages.AT_MOST_MAX_CHARACTERS) String name,
        String description) {
}

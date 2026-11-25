package com.egroup.creawmerl.platform.usermanagement.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** POST {@code /admin/role-assignments} body. A missing {@code pillarId} assigns the role for all pillars. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateUserRoleDto(@NotNull(message = "Choose a user.") @Positive(message = UserMessages.NOT_A_VALID_ID) Integer userId,
        @NotNull(message = UserMessages.CHOOSE_ROLE) @Positive(message = UserMessages.NOT_A_VALID_ID) Integer roleId,
        @Positive(message = UserMessages.NOT_A_VALID_ID) Integer pillarId) {
}

package com.egroup.creawmerl.platform.usermanagement.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** POST {@code /admin/permission-grants} body: the role to give the permission to. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateRolePermissionDto(@NotNull(message = UserMessages.CHOOSE_ROLE) @Positive(message = UserMessages.NOT_A_VALID_ID) Integer roleId,
        @NotNull(message = "Choose a permission.") @Positive(message = UserMessages.NOT_A_VALID_ID) Integer permissionId) {
}

package com.egroup.creawmerl.platform.usermanagement.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * PATCH {@code /admin/permissions/:id}: only the name and description change; a field left out is
 * unchanged and an empty description clears it.
 */
public record UpdatePermissionDto(
        @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = UserMessages.NAME_NOT_EMPTY) @Size(max = 160, message = UserMessages.AT_MOST_MAX_CHARACTERS) String name,
        String description) {
}

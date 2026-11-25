package com.egroup.creawmerl.platform.usermanagement.dto;

import com.egroup.creawmerl.shared.model.RecordStatus;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Switches a {@code user_role} or {@code role_permission} link on or off; left out, it is unchanged.
 * Deleting and restoring are their own routes.
 */
public record UpdateStatusDto(@JsonProperty("status") RecordStatus status) {
}

package com.egroup.creawmerl.platform.pipeline.dto;

import com.egroup.creawmerl.platform.pipeline.model.StageAction;
import com.egroup.creawmerl.platform.pipeline.model.StageDirection;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotNull;

/**
 * PATCH {@code /admin/pipelines/:id?operation=stage} (portal contract, Pipelines), with camelCase
 * keys. {@code action} decides which of the other fields are needed; the service
 * checks them and refuses the ones the action doesn't use.
 */
public record StageCommandDto(@NotNull(message = UserMessages.REQUIRED) StageAction action, String name, Integer position,
        Integer stageId, StageDirection direction) {
}

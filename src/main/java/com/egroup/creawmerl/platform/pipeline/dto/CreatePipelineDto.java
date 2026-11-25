package com.egroup.creawmerl.platform.pipeline.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** POST {@code /admin/pipelines}: a pillar's pipeline with its first and last stages; names are checked by the service. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreatePipelineDto(@NotNull(message = UserMessages.REQUIRED) @Positive(message = UserMessages.REQUIRED) Integer pillarId,
        String name, String firstStage, String lastStage) {
}

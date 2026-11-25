package com.egroup.creawmerl.platform.usermanagement.dto;

import com.egroup.creawmerl.platform.usermanagement.model.StaffServiceCode;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateUserServiceAssignmentDto(
        @NotNull @Positive Integer userId,
        @NotNull @Positive Integer pillarId,
        @NotNull StaffServiceCode serviceCode) {
}

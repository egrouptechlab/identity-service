package com.stride.identity.merchant.dto;

import com.stride.identity.merchant.model.KybSubjectType;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record KybCheckRequest(@NotNull KybSubjectType subjectType, @NotNull Long subjectId,
                              @NotBlank String mode, String result, String note) {}

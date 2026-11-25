package com.stride.onboarding.merchant.dto;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record KybCheckRequest(@NotBlank String subjectType, @NotNull Long subjectId,
                              @NotBlank String mode, String result, String note) {}

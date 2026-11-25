package com.stride.identity.merchant.dto;

import jakarta.validation.constraints.NotNull;

import com.stride.identity.merchant.model.KybDecision;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record KybDecisionRequest(@NotNull KybDecision decision, String reason) {}

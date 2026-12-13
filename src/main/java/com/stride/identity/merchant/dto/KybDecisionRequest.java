package com.stride.identity.merchant.dto;

import jakarta.validation.constraints.NotNull;

import com.stride.identity.merchant.model.KybDecision;

/** Request to approve or reject a merchant's KYB submission. */
public record KybDecisionRequest(@NotNull KybDecision decision, String reason) {}

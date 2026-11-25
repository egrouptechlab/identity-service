package com.stride.onboarding.merchant.dto;

/** Audit action and its actor for a merchant profile. */
public record AuditActor(String action, MerchantProfileDto.Actor actor) {}

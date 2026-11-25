package com.stride.identity.merchant.model;

import com.stride.identity.merchant.dto.MerchantProfileResponse;

/** Audit action and its actor for a merchant profile. */
public record AuditActor(String action, MerchantProfileResponse.Actor actor) {}

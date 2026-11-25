package com.stride.onboarding.merchant.service;

/**
 * A merchant's effective status, derived on every read, never stored (`references/domain.md` ->
 * Derived fields).
 */
public enum EffectiveStatus {
    CLOSED,
    SUSPENDED,
    KYB_PENDING,
    ACTIVE
}

package com.stride.identity.shared.exception;

/**
 * Every {@code errorCode} value the Merchant Onboarding API spec's Conventions section defines
 * (psp-platform's {@code references/api-conventions.md}). 200/201, 401 and 404 carry no
 * {@code errorCode} at all — don't invent one for those. Don't add a value here without adding it
 * to the spec's status table first.
 */
public enum ErrorCode {
    FORBIDDEN,
    KYB_MAKER_CHECKER,
    VALIDATION,
    DUPLICATE,
    UNKNOWN_FIELD,
    KYB_BLOCKED,
    FEATURE_NOT_ALLOWED,
    SERVICE_NOT_SYNCED,
    FEE_PLAN_OVERLAP,
    NOT_VERIFIED,
    MERCHANT_NOT_ACTIVE,
    MERCHANT_ROLE_ONLY,
    LIVE_NOT_ALLOWED,
    ACCOUNT_LOCKED,
    RATE_LIMITED
}

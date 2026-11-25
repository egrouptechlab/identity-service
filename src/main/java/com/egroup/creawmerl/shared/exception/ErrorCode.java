package com.egroup.creawmerl.shared.exception;

/**
 * Stable {@code errorCode} values a client can branch on, exactly as listed in the mobile
 * contract's Response envelope section. The portal may ignore them. Do not add a value here
 * without adding it to the contract first.
 */
public enum ErrorCode {
    VALIDATION_FAILED,
    NOT_FOUND,
    FORBIDDEN,
    DUPLICATE,
    ALREADY_ENROLLED,
    NOT_ENROLLED,
    REFERRAL_ACTIVE,
    FORM_LOCKED,
    GROUP_NOT_APPROVED,
    PATH_NOT_ACTIVE,
    PATH_ALREADY_ACTIVE,
    STAGE_NOT_SKIPPABLE,
    NO_PLACEMENT,
    SESSION_REQUIRED,
    DEPENDENCY_REJECTED,
    APP_UPGRADE_REQUIRED,
    RATE_LIMITED,
    INTERNAL_ERROR,
    PASSWORD_TOO_WEAK,
    PASSWORD_REUSED
}

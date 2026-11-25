package com.stride.onboarding.shared.exception;

import org.springframework.http.HttpStatus;

/** 423: the account is temporarily locked after too many failed sign-in attempts. */
public class LockedException extends ApiException {

    public LockedException(final String message) {
        super(HttpStatus.LOCKED, ErrorCode.ACCOUNT_LOCKED, message, null);
    }
}

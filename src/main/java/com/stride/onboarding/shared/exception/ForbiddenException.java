package com.stride.onboarding.shared.exception;

import org.springframework.http.HttpStatus;

/** 403: the caller lacks the permission for this route. */
public class ForbiddenException extends ApiException {

    public ForbiddenException(final String message) {
        super(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, message, null);
    }

    private ForbiddenException(final ErrorCode errorCode, final String message) {
        super(HttpStatus.FORBIDDEN, errorCode, message, null);
    }

    /** The caller who wrote the merchant's creation audit row can't also approve its KYB (maker-checker). */
    public static ForbiddenException makerChecker(final String message) {
        return new ForbiddenException(ErrorCode.KYB_MAKER_CHECKER, message);
    }
}

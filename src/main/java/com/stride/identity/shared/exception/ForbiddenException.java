package com.stride.identity.shared.exception;

import org.springframework.http.HttpStatus;

/** 403: the caller lacks the permission for this route. */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, message, null);
    }

    private ForbiddenException(ErrorCode errorCode, String message) {
        super(HttpStatus.FORBIDDEN, errorCode, message, null);
    }

    /** The caller who wrote the merchant's creation audit row can't also approve its KYB (maker-checker). */
    public static ForbiddenException makerChecker(String message) {
        return new ForbiddenException(ErrorCode.KYB_MAKER_CHECKER, message);
    }
}

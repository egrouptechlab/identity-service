package com.egroup.creawmerl.shared.exception;

import org.springframework.http.HttpStatus;

/** 403: the caller lacks the permission, or (at sign-in only) the credentials or code are wrong. */
public class ForbiddenException extends ApiException {

    public ForbiddenException(final String message) {
        super(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, message, null);
    }
}

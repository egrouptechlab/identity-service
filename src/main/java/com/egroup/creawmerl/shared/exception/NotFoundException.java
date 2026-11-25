package com.egroup.creawmerl.shared.exception;

import org.springframework.http.HttpStatus;

/** 404: the record or route does not exist or is intentionally undisclosed. */
public class NotFoundException extends ApiException {

    public NotFoundException(final String message) {
        super(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, message, null);
    }
}

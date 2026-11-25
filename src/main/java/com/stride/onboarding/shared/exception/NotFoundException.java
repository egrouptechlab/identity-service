package com.stride.onboarding.shared.exception;

import org.springframework.http.HttpStatus;

/** 404: the record or route does not exist. Carries no {@code errorCode}, per the spec's table. */
public class NotFoundException extends ApiException {

    public NotFoundException(final String message) {
        super(HttpStatus.NOT_FOUND, null, message, null);
    }
}

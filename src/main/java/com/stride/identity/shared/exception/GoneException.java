package com.stride.identity.shared.exception;

import org.springframework.http.HttpStatus;

/** 410: what the request refers to has expired or was already used, such as a sign-in challenge. */
public class GoneException extends ApiException {

    public GoneException(final String message) {
        super(HttpStatus.GONE, null, message, null);
    }
}

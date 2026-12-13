package com.stride.identity.shared.exception;

import org.springframework.http.HttpStatus;

/** 409: an incompatible operation is already in progress. */
public class ConflictException extends ApiException {
    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, null, message, null);
    }
}

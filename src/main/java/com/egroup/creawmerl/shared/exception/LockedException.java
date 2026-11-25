package com.egroup.creawmerl.shared.exception;

import org.springframework.http.HttpStatus;

/** 423: sign-in is locked after repeated failed attempts. */
public class LockedException extends ApiException {

    public LockedException(final String message) {
        super(HttpStatus.LOCKED, null, message, null);
    }
}

package com.egroup.creawmerl.shared.exception;

import org.springframework.http.HttpStatus;

/** 410: the sign-in challenge has expired or was ended by too many wrong codes. */
public class GoneException extends ApiException {

    public GoneException(final String message) {
        super(HttpStatus.GONE, null, message, null);
    }
}

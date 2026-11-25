package com.egroup.creawmerl.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * 503: a dependency the request needs (Redis, a message delivery provider) failed.
 * Used so a failure is reported, never hidden behind a fake success. The cause is logged, not
 * returned.
 */
public class ServiceUnavailableException extends ApiException {

    public ServiceUnavailableException(final String message, final Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.INTERNAL_ERROR, message, null);
        initCause(cause);
    }
}

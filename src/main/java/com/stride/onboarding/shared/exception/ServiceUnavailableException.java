package com.stride.onboarding.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * 503: a dependency the request needs (Redis) failed. Used so a failure is reported, never hidden
 * behind a misleading 401, which would sign the caller out. The cause is logged, never returned.
 */
public class ServiceUnavailableException extends ApiException {

    public ServiceUnavailableException(final String message, final Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, null, message, null);
        initCause(cause);
    }
}

package com.stride.onboarding.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * 401: a missing, expired or revoked access token. Carries no {@code errorCode}, per the spec's
 * table. Never used for a missing permission (that's {@link ForbiddenException}).
 */
public class UnauthorizedException extends ApiException {

    public UnauthorizedException(final String message) {
        super(HttpStatus.UNAUTHORIZED, null, message, null);
    }
}

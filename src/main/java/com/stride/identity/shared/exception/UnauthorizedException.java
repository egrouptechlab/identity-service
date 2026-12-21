package com.stride.identity.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * 401: the caller's identity is not proven. Either the access token is missing, expired or revoked,
 * or a sign-in used a wrong password, client secret or code. Carries no {@code errorCode}, per the
 * spec's table. Never used for a missing permission (that's {@link ForbiddenException}).
 */
public class UnauthorizedException extends ApiException {

    public UnauthorizedException(final String message) {
        super(HttpStatus.UNAUTHORIZED, null, message, null);
    }

    /** A failed sign-in. The same for every cause, so it never reveals which accounts exist. */
    public static UnauthorizedException invalidCredentials() {
        return new UnauthorizedException("Invalid credentials.");
    }
}

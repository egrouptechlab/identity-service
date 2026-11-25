package com.egroup.creawmerl.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * 401: a missing, expired, revoked or invalid access token, refresh token or reset code.
 * Never used for a missing permission (that is {@link ForbiddenException}).
 */
public class UnauthorizedException extends ApiException {

    public UnauthorizedException(final String message) {
        super(HttpStatus.UNAUTHORIZED, null, message, null);
    }
}

package com.egroup.creawmerl.shared.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** 429: too many requests in the current window. {@code retryAfterSeconds} becomes the Retry-After header. */
@Getter
public class RateLimitedException extends ApiException {

    private final long retryAfterSeconds;

    public RateLimitedException(final String message, final long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.RATE_LIMITED, message, null);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}

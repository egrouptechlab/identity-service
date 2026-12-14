package com.stride.identity.shared.exception;

import java.time.Duration;
import java.util.Optional;
import org.springframework.http.HttpStatus;

/** 429: too many requests in the current window. {@code retryAfter} is sent as the Retry-After header. */
public class RateLimitedException extends ApiException {

    private final Duration retryAfter;

    public RateLimitedException(final String message, final Duration retryAfter) {
        super(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.RATE_LIMITED, message, null);
        this.retryAfter = retryAfter;
    }

    @Override
    public Optional<Duration> getRetryAfter() {
        return Optional.of(retryAfter);
    }
}

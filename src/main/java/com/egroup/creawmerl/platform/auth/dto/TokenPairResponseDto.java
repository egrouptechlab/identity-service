package com.egroup.creawmerl.platform.auth.dto;

import java.time.Instant;

/**
 * The session's tokens, as {@code /auth/otp/verify} and {@code /auth/refresh} return them.
 * {@link #toString()} leaves the tokens out.
 */
public record TokenPairResponseDto(String token, Instant expireAt, String refreshToken, Instant refreshExpireAt) {

    @Override
    public String toString() {
        return "TokenPairResponseDto[expireAt=%s, refreshExpireAt=%s]".formatted(expireAt, refreshExpireAt);
    }
}

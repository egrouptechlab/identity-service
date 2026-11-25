package com.stride.onboarding.auth.dto;

import java.time.Instant;

/**
 * The session's tokens, as sign-in and refresh return them. {@link #toString()} leaves the tokens
 * out, so a stray log statement never prints a live credential.
 */
public record TokenPairResponseDto(String accessToken, Instant accessExpireAt, String refreshToken, Instant refreshExpireAt,
                                   boolean passwordChangeRequired) {

    public TokenPairResponseDto(String accessToken, Instant accessExpireAt, String refreshToken, Instant refreshExpireAt) {
        this(accessToken, accessExpireAt, refreshToken, refreshExpireAt, false);
    }

    @Override
    public String toString() {
        return "TokenPairResponseDto[accessExpireAt=%s, refreshExpireAt=%s]".formatted(accessExpireAt, refreshExpireAt);
    }
}

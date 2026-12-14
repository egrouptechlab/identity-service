package com.stride.identity.auth.dto;

import java.time.Instant;

/**
 * The session's tokens, as sign-in and refresh return them. {@link #toString()} leaves the tokens
 * out, so a stray log statement never prints a live credential.
 */
public record TokenPairResponse(String accessToken, Instant accessExpireAt, String refreshToken, Instant refreshExpireAt,
                                   boolean passwordChangeRequired) implements LoginOutcome {

    public TokenPairResponse(String accessToken, Instant accessExpireAt, String refreshToken, Instant refreshExpireAt) {
        this(accessToken, accessExpireAt, refreshToken, refreshExpireAt, false);
    }

    @Override
    public String toString() {
        return "TokenPairResponse[accessExpireAt=%s, refreshExpireAt=%s]".formatted(accessExpireAt, refreshExpireAt);
    }
}

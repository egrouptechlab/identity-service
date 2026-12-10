package com.stride.identity.auth.dto;

import java.time.Instant;

/** A machine access token. Client credentials do not receive refresh tokens. */
public record ClientAccessTokenResponse(String accessToken, Instant accessExpireAt, String tokenType) {
    @Override
    public String toString() {
        return "ClientAccessTokenResponse[accessExpireAt=%s, tokenType=%s]".formatted(accessExpireAt, tokenType);
    }
}

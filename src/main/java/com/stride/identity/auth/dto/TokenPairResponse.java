package com.stride.identity.auth.dto;

import java.time.Instant;
import lombok.Builder;
import lombok.ToString;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/**
 * The session's tokens, as sign-in and refresh return them. {@code toString()} leaves the tokens
 * out, so a stray log statement never prints a live credential.
 */
@Value
@Builder(toBuilder = true)
@Jacksonized
public class TokenPairResponse implements LoginOutcome {
    @ToString.Exclude
    String accessToken;
    Instant accessExpireAt;
    @ToString.Exclude
    String refreshToken;
    Instant refreshExpireAt;
    /** {@code true} when the user must change their password before their roles take effect. */
    boolean passwordChangeRequired;
}

package com.stride.identity.auth.dto;

import java.time.Instant;
import lombok.ToString;
import lombok.Value;

/** A machine access token. Client credentials do not receive refresh tokens. */
@Value
public class ClientAccessTokenResponse {
    @ToString.Exclude
    String accessToken;
    Instant accessExpireAt;
    String tokenType;
}

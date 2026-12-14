package com.stride.identity.auth.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/**
 * What a refresh token stands for, stored as JSON under {@code central-auth:refresh:<hash(refreshToken)>}:
 * the user, the session family the token belongs to, and when that family's sign-in ends. Spending the
 * token deletes it ({@link SessionService#refreshSession}); its expiry is kept by every rotation.
 */
@Value
@Builder
@Jacksonized
@JsonIgnoreProperties(ignoreUnknown = true)
class RefreshSession {
    long userAccountId;
    String familyId;
    Instant refreshExpireAt;
}

package com.stride.identity.platform.security;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/**
 * Who is making the request: the signed-in user or API client behind an access token. Sign-in and
 * credential exchange store it as JSON in Redis under the token's hash; {@link HeaderAuthFilter}
 * reads it back on each request, and controllers receive it as the authenticated principal.
 *
 * <p>The family id links every token issued from one sign-in, so ending the family ends them all.
 * Roles and permissions are not stored here: {@link RequestAuthorityResolver} looks them up.</p>
 */
@Value
@Builder
@Jacksonized
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class AccessSession {
    PrincipalType principalType;
    /** The {@code user_account.id} or {@code api_client.id}, depending on {@code principalType}. */
    long principalId;
    String familyId;

    /** Which {@code identity.sql} table the session's {@code principalId} is a row of. */
    public enum PrincipalType {
        USER,
        API_CLIENT
    }

    /** {@code true} when a person (a {@code user_account} row) is signed in. */
    @JsonIgnore
    public boolean isUser() {
        return principalType == PrincipalType.USER;
    }

    /** The {@code user_account.id} when a user is signed in, otherwise {@code null}. */
    public Long userAccountIdOrNull() {
        return isUser() ? principalId : null;
    }

    /** The {@code api_client.id} when an API client is signed in, otherwise {@code null}. */
    public Long apiClientIdOrNull() {
        return principalType == PrincipalType.API_CLIENT ? principalId : null;
    }

    /** A stable text id for the principal, e.g. {@code USER:42}. */
    public String principalKey() {
        return principalType + ":" + principalId;
    }
}

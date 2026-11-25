package com.stride.onboarding.shared.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.stride.onboarding.shared.security.HeaderAuthFilter;
import com.stride.onboarding.shared.security.RequestAuthorityResolver;

/**
 * The value stored at {@code auth:access:<hash(token)>}: which principal the session belongs to
 * and its session family, for revocation (logout, a disabled account, token-reuse detection).
 * Written by sign-in and credential exchange, and read by {@link HeaderAuthFilter}.
 * Holds no authority codes: those come from {@link RequestAuthorityResolver}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AccessSession(PrincipalType principalType, long principalId, String familyId) {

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

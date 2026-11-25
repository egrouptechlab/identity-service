package com.egroup.creawmerl.platform.security;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * The value stored at {@code auth:access:<hash(token)>}: whose session it is, which session family it
 * belongs to, and, for a third-party system signed in with a client key and secret, which
 * {@code api_client} it is ({@code null} for a staff sign-in). Written by the auth module, read by
 * {@link HeaderAuthFilter}. Holds no permissions: those come from PermissionEvaluator. Sessions stored
 * before {@code clientId} existed read as staff sessions.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AccessSession(Integer userId, String familyId, Integer clientId) {

    /** A staff session: a person who signed in with a password and a code. */
    public AccessSession(final Integer userId, final String familyId) {
        this(userId, familyId, null);
    }
}

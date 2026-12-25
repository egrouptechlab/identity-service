package com.stride.identity.platform.security;

/** Which {@code identity.sql} table an {@link AccessSession}'s {@code principalId} is a row of. */
public enum PrincipalType {
    USER,
    API_CLIENT
}

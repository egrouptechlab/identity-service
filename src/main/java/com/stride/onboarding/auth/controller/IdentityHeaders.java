package com.stride.onboarding.auth.controller;

/** Response headers of {@code POST /identity/auth/validate}, read by the gateway and peer services. */
public final class IdentityHeaders {

    public static final String USER_ID = "X-User-Id";
    public static final String USER_ROLES = "X-User-Roles";
    public static final String USER_GRANTS = "X-User-Grants";
    public static final String USER_GRANTS_SIGNED = "X-User-Grants-Signed";

    private IdentityHeaders() {
    }
}

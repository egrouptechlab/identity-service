package com.stride.identity.auth.controller;

import lombok.experimental.UtilityClass;

/** Response headers of {@code POST /identity/auth/validate}, read by the gateway and peer services. */
@UtilityClass
public class IdentityHeaders {

    public static final String USER_ID = "X-User-Id";
    public static final String USER_ROLES = "X-User-Roles";
    public static final String USER_GRANTS = "X-User-Grants";
    public static final String USER_GRANTS_SIGNED = "X-User-Grants-Signed";

}

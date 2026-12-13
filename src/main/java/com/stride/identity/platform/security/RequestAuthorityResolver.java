package com.stride.identity.platform.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Collection;

/** The signed-in principal's permission codes for the current request. */
public interface RequestAuthorityResolver {

    /** The permission codes this principal holds on the current request. */
    Collection<String> resolveAuthorityCodesForRequest(AccessSession session, HttpServletRequest request);
}

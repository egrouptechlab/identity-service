package com.egroup.creawmerl.shared.security;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Collection;

/** The signed-in user's grants for the current request, read once and kept on it. */
public interface RequestAuthorityResolver {

    /** The codes the user holds for any pillar: the request's authorities. */
    Collection<String> resolveAuthorityCodesForRequest(int userId, HttpServletRequest request);

    /** Whether the user holds the code for this pillar, directly or through an all-pillar assignment. */
    boolean holdsForPillar(int userId, HttpServletRequest request, PermissionCode code, int pillarId);
}

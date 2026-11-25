package com.stride.onboarding.auth.dto;

import java.util.List;

/**
 * The shape serialised into the {@code X-User-Grants} header: every role the session's principal
 * holds. {@code organisationId} is set only when the active merchant grants have one
 * unambiguous organisation; users with several merchants need a scoped introspection contract.
 */
public record UserGrants(Long organisationId, List<RoleGrant> roleGrants) {
}

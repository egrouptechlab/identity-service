package com.stride.identity.auth.model;

import java.util.List;
import lombok.Value;

/**
 * The shape serialised into the {@code X-User-Grants} header: every role the session's principal
 * holds. {@code organisationId} is set only when the active merchant grants have one
 * unambiguous organisation; users with several merchants need a scoped introspection contract.
 */
@Value
public class UserGrants {
    Long organisationId;
    List<RoleGrant> roleGrants;
}

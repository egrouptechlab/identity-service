package com.stride.identity.auth.model;

import lombok.Value;

/**
 * One role held by the session's principal, as reported in {@code X-User-Grants}.
 * {@code organisationId} is null for a platform role, or the merchant id for a scoped role.
 */
@Value
public class RoleGrant {
    String role;
    Long organisationId;
}

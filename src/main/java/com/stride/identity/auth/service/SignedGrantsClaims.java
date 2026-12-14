package com.stride.identity.auth.service;

import lombok.experimental.UtilityClass;

/**
 * The Stride-specific claim names in the signed grants token ({@link SignedGrantsSigner}), exactly as
 * Collection, Payout and Finance read them; renaming one breaks their {@code SignedGrantsVerifier}.
 * The standard JWT claims ({@code iss}, {@code sub}, {@code aud}, ...) are named by Nimbus.
 */
@UtilityClass
class SignedGrantsClaims {
    static final String ROLES = "roles";
    static final String ROLE_GRANTS = "roleGrants";
    static final String GRANT_SCHEMA_VERSION = "grantSchemaVersion";
    /** Set only when every merchant grant is for the same merchant; kept for peers that predate {@link #ROLE_GRANTS}. */
    static final String ORGANISATION_ID = "organisationId";
    /** Inside each {@link #ROLE_GRANTS} entry: the role code. */
    static final String GRANT_ROLE = "role";
    /** Inside each {@link #ROLE_GRANTS} entry: {@code GLOBAL} or {@code MERCHANT}. */
    static final String GRANT_SCOPE = "scope";
}

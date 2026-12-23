package com.stride.identity.platform.reference;

/**
 * Status of a user's membership of one merchant
 * ({@link com.stride.identity.platform.organisation.OrganisationUser}), independent of the account's own status. Stored by name.
 */
public enum MerchantUserStatus {
    ACTIVE,
    SUSPENDED
}

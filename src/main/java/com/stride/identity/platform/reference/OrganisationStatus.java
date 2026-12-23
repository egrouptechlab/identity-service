package com.stride.identity.platform.reference;

/**
 * Status of an {@link com.stride.identity.platform.organisation.Organisation}. A captured merchant
 * starts {@code PENDING} and becomes {@code ACTIVE} when its KYB is approved. Stored by name.
 */
public enum OrganisationStatus {
    PENDING,
    ACTIVE,
    SUSPENDED,
    CLOSED
}

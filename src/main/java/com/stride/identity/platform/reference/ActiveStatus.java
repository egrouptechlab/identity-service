package com.stride.identity.platform.reference;

/**
 * Status of a row that is either in use or switched off: people, roles, permissions, role assignments,
 * countries, currencies, products, organisation addresses and people, KYC checks and email verifications. Stored by name.
 */
public enum ActiveStatus {
    ACTIVE,
    INACTIVE
}

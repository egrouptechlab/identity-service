package com.stride.identity.platform.reference;

/**
 * Status of a {@link com.stride.identity.platform.account.UserAccount}. A self-registered customer
 * starts {@code PENDING} until their email is verified; only an {@code ACTIVE} account can sign in. Stored by name.
 */
public enum AccountStatus {
    PENDING,
    ACTIVE,
    SUSPENDED
}

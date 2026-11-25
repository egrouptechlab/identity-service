package com.egroup.creawmerl.shared.model;

/**
 * The lifecycle every table shares in its {@code status} column: a row is in use or retired.
 * Tables that keep their own workflow in that column name its values in their own enum
 * ({@code UserStatus} adds {@code INVITED}; referrals and grant applications have their own).
 */
public enum RecordStatus {
    ACTIVE,
    INACTIVE
}

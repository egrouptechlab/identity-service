package com.egroup.creawmerl.platform.usermanagement.model;

/** A user's {@code status}: the shared lifecycle plus {@code INVITED}, an account whose password isn't set yet. */
public enum UserStatus {
    ACTIVE,
    INACTIVE,
    /** Created by an administrator; becomes {@code ACTIVE} when the user sets a password with the invitation code. */
    INVITED
}

package com.stride.identity.platform.account;

/** Reads the current sign-in lockout state for a user account. */
public interface AccountLockoutReader {
    boolean isLocked(long userAccountId, String username);
}

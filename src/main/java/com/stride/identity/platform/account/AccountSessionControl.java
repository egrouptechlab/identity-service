package com.stride.identity.platform.account;

/**
 * What other modules may do to a user's sign-in state without depending on the auth module: the
 * auth module implements it ({@code AuthAccountSessionControl}), and a module that changes a
 * user's access, such as merchant user administration, calls it.
 */
public interface AccountSessionControl {

    /** Revokes sessions immediately; a Redis failure aborts the caller's database transaction. */
    void endAllSessions(long userAccountId);

    /** Clears a sign-in lockout caused by too many wrong passwords. */
    void clearSignInLockout(long userAccountId, String username);
}

package com.stride.identity.auth.service;

import com.stride.identity.platform.account.AccountSessionControl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Keeps merchant and user administration independent of the auth module. */
@Service
@RequiredArgsConstructor
public class AuthAccountSessionControl implements AccountSessionControl {

    private final SessionService sessions;
    private final SignInLockout signInLockout;

    @Override
    public void endAllSessions(long userAccountId) {
        sessions.revokeAllSessions(userAccountId);
    }

    @Override
    public void clearSignInLockout(long userAccountId) {
        signInLockout.unlock(signInLockout.subjectForAccount(userAccountId));
    }
}

package com.stride.identity.auth.service;

import com.stride.identity.platform.account.AccountSessionControl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** The auth module's implementation of {@link AccountSessionControl}. */
@Service
@RequiredArgsConstructor
public class AuthAccountSessionControl implements AccountSessionControl {

    private final SessionService sessionService;
    private final SignInLockout signInLockout;

    @Override
    public void endAllSessions(final long userAccountId) {
        sessionService.revokeAllSessions(userAccountId);
    }

    @Override
    public void clearSignInLockout(final long userAccountId, final String username) {
        signInLockout.unlock(signInLockout.subjectFor(userAccountId, username));
    }
}

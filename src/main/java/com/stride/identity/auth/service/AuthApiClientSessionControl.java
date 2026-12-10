package com.stride.identity.auth.service;

import com.stride.identity.platform.account.ApiClientSessionControl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Keeps merchant administration independent of the auth module. */
@Service
@RequiredArgsConstructor
public class AuthApiClientSessionControl implements ApiClientSessionControl {
    private final SessionService sessions;

    @Override
    public void endAllSessions(final long apiClientId) {
        sessions.revokeAllClientSessions(apiClientId);
    }
}

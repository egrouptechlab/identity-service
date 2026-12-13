package com.stride.identity.platform.account;

/** Revokes machine sessions during an API client's credential or status change. */
public interface ApiClientSessionControl {
    void endAllSessions(long apiClientId);
}

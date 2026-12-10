package com.stride.identity.platform.account;

/** Revokes machine sessions when merchant administration changes a client's credentials or status. */
public interface ApiClientSessionControl {
    void endAllSessions(long apiClientId);
}

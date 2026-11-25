package com.stride.identity.platform.notification;

public interface CredentialDelivery {
    void deliver(String email, String username, String initialPassword);
}

package com.stride.onboarding.auth.service;

public interface CredentialDelivery {
    void deliver(String email, String username, String initialPassword);
}

package com.stride.onboarding.auth.service;
import com.stride.onboarding.shared.exception.ServiceUnavailableException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!dev & !local & !test")
public class UnconfiguredCredentialDelivery implements CredentialDelivery {
    @Override public void deliver(String email, String username, String initialPassword) {
        throw new ServiceUnavailableException("Credential delivery provider is not configured.", null);
    }
}

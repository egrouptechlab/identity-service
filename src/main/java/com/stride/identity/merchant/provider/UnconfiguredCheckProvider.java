package com.stride.identity.merchant.provider;

import com.stride.identity.merchant.model.KybSubjectType;
import com.stride.identity.shared.exception.ServiceUnavailableException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Production fallback when no KYB provider is configured. It fails closed with a service
 * unavailable error rather than returning a fabricated check result.
 */
@Service
@Profile("prod")
public class UnconfiguredCheckProvider implements CheckProvider {
    @Override
    public CheckOutcome run(KybSubjectType subjectType, long subjectId) {
        throw new ServiceUnavailableException("KYB check provider is not configured.", new IllegalStateException());
    }
}

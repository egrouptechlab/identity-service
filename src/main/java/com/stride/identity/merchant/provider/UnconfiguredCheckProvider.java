package com.stride.identity.merchant.provider;

import com.stride.identity.merchant.model.KybSubjectType;
import com.stride.identity.shared.exception.ServiceUnavailableException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("prod")
public class UnconfiguredCheckProvider implements CheckProvider {
    @Override
    public CheckOutcome run(KybSubjectType subjectType, long subjectId) {
        throw new ServiceUnavailableException("KYB check provider is not configured.", new IllegalStateException());
    }
}

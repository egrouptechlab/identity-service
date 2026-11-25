package com.stride.onboarding.merchant.service;
import com.stride.onboarding.merchant.dto.CheckOutcome;
import com.stride.onboarding.shared.exception.ServiceUnavailableException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("prod")
public class UnconfiguredCheckProvider implements CheckProvider {
    @Override
    public CheckOutcome run(String subjectType, long subjectId) {
        throw new ServiceUnavailableException("KYB check provider is not configured.", new IllegalStateException());
    }
}

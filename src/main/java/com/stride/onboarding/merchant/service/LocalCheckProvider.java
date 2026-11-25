package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.dto.CheckOutcome;
import com.stride.onboarding.merchant.model.KybCheckCodes;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/** Development adapter never auto-passes a real merchant. */
@Service
@Profile({"local", "dev"})
public class LocalCheckProvider implements CheckProvider {
    @Override
    public CheckOutcome run(String subjectType, long subjectId) {
        return new CheckOutcome("LOCAL", KybCheckCodes.REVIEW);
    }
}

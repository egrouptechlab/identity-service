package com.stride.identity.merchant.provider;

import com.stride.identity.merchant.model.KybSubjectType;

import com.stride.identity.merchant.model.KybCheckCodes;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/** Development adapter never auto-passes a real merchant. */
@Service
@Profile({"local", "dev"})
public class LocalCheckProvider implements CheckProvider {
    @Override
    public CheckOutcome run(KybSubjectType subjectType, long subjectId) {
        return new CheckOutcome("LOCAL", KybCheckCodes.REVIEW);
    }
}

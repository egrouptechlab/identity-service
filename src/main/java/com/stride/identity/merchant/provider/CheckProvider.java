package com.stride.identity.merchant.provider;

import com.stride.identity.merchant.model.KybSubjectType;

/** External provider boundary for a requested KYB check. */
public interface CheckProvider {
    CheckOutcome run(KybSubjectType subjectType, long subjectId);
}

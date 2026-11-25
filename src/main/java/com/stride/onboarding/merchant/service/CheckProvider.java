package com.stride.onboarding.merchant.service;
import com.stride.onboarding.merchant.dto.CheckOutcome;

/** External provider boundary for a requested KYB check. */
public interface CheckProvider {
    CheckOutcome run(String subjectType, long subjectId);
}

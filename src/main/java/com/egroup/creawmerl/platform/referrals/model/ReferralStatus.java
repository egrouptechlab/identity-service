package com.egroup.creawmerl.platform.referrals.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Where a referral stands, stored by name in {@code referral.status}. Every referral starts {@code NEW}, the
 * only status that changes and the only active one: it blocks another referral of the same participant.
 */
@Getter
@RequiredArgsConstructor
public enum ReferralStatus {
    NEW("PENDING"),
    ACCEPTED("ACCEPTED"),
    DECLINED("REJECTED"),
    WITHDRAWN("WITHDRAWN");

    /** The name the field app uses (mobile contract, Referrals). */
    private final String fieldName;
}

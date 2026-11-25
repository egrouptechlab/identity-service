package com.egroup.creawmerl.platform.referrals.dto;

/** The body of accepting, declining or withdrawing a referral: optional {@code notes}, which replace the referral's notes. */
public record RespondToReferralDto(String notes) {
}

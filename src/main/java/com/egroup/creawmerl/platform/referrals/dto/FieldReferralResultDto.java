package com.egroup.creawmerl.platform.referrals.dto;

/** The outcome of a field referral: the referral, and whether this request made it (201) or replayed an earlier one (200). */
public record FieldReferralResultDto(FieldReferralResponseDto referral, boolean created) {
}

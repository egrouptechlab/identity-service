package com.egroup.creawmerl.platform.referrals.dto;

/** A correction of a {@code NEW} referral ({@code PATCH /referrals/:id}): {@code null} leaves a field, {@code ""} clears it. */
public record UpdateReferralDto(String triggerReason, String notes) {
}

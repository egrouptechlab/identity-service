package com.egroup.creawmerl.platform.referrals.dto;

/** An enrolment the caller may refer from ({@code GET /referrals/origins}): its pillar, participant and entry category. */
public record ReferralOriginDto(Integer enrollmentId, Integer pillarId, NamedItemDto participant, String category) {
}

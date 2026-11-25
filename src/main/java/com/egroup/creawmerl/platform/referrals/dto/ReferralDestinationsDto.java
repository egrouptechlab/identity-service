package com.egroup.creawmerl.platform.referrals.dto;

import java.util.List;

/** Where a referral may go ({@code GET /referrals/destinations}): the active pillars, and the active partner institutions. */
public record ReferralDestinationsDto(List<Integer> internalPillarIds, List<NamedItemDto> partnerInstitutions) {
}

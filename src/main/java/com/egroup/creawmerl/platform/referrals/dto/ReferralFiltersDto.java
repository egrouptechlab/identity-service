package com.egroup.creawmerl.platform.referrals.dto;

import com.egroup.creawmerl.platform.referrals.model.ReferralStatus;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import lombok.Getter;
import lombok.Setter;

/**
 * The filters of the referral list ({@code GET /referrals}): paging, {@code status}, a {@code search} on the
 * participant's name or CREAW ID, and {@code facet=status} for the counts.
 */
@Getter
@Setter
public class ReferralFiltersDto extends PagedFiltersDto {

    /** The one facet the list counts. */
    public static final String STATUS_FACET = "status";

    private ReferralStatus status;
    private String facet;

}

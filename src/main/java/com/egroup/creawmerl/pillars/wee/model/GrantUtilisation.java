package com.egroup.creawmerl.pillars.wee.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * How much of the grant has been put to use ({@code wee_bds_visits.grant_utilisation}), served as
 * {@code GRANT_UTILISATION}.
 */
@Getter
@RequiredArgsConstructor
public enum GrantUtilisation {
    UNDER_50("Under 50%"),
    PCT_50_99("50–99%"),
    PCT_100("100%");

    /** The name shown in {@code /references}. */
    private final String label;
}

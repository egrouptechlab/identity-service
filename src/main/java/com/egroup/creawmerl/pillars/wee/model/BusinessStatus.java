package com.egroup.creawmerl.pillars.wee.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Whether a WEE business is trading ({@code wee_bds_visits.business_status},
 * {@code wee_graduations.business_status_at_exit}), served as {@code BUSINESS_STATUS}.
 */
@Getter
@RequiredArgsConstructor
public enum BusinessStatus {
    OPERATING("Operating"),
    PAUSED("Paused"),
    CLOSED("Closed");

    /** The name shown in {@code /references}. */
    private final String label;
}

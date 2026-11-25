package com.egroup.creawmerl.pillars.wee.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * How a business's revenue is moving ({@code wee_bds_visits.revenue_trend}), served as {@code REVENUE_TREND}.
 */
@Getter
@RequiredArgsConstructor
public enum RevenueTrend {
    DOWN("Down"),
    FLAT("Flat"),
    UP("Up");

    /** The name shown in {@code /references}. */
    private final String label;
}

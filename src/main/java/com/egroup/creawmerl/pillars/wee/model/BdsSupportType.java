package com.egroup.creawmerl.pillars.wee.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The support given on a BDS visit ({@code wee_bds_visits.support_type}), served as
 * {@code WEE_BDS_SUPPORT_TYPE}.
 */
@Getter
@RequiredArgsConstructor
public enum BdsSupportType {
    BUSINESS_COACHING("Business coaching"),
    MARKET_LINKAGE("Market linkage"),
    RECORD_KEEPING("Record keeping");

    /** The name shown in {@code /references}. */
    private final String label;
}

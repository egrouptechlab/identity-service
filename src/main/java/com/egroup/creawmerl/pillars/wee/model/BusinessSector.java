package com.egroup.creawmerl.pillars.wee.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The sector of a WEE grant award's business, stored by name in
 * {@code wee_grant_awards.business_sector}. A new sector is a new constant. A constant that rows
 * use is never removed, so old awards keep their sector.
 */
@Getter
@RequiredArgsConstructor
public enum BusinessSector {

    AGRIBUSINESS("Agribusiness"),
    ARTS_CRAFTS("Arts & crafts"),
    BEAUTY("Beauty & cosmetology"),
    FOOD_BEVERAGE("Food & beverage"),
    RETAIL("Retail & trade"),
    TAILORING_TEXTILES("Tailoring & textiles"),
    TECHNOLOGY("Technology & digital services"),
    TRANSPORT_LOGISTICS("Transport & logistics"),
    OTHER("Other");

    /** The name shown in {@code /references}. */
    private final String label;
}

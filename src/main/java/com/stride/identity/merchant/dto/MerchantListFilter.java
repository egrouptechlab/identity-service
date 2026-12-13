package com.stride.identity.merchant.dto;

import com.stride.identity.merchant.model.MerchantFeature;
import com.stride.identity.shared.dto.ListFilter;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

/**
 * The merchant list's and board's filters: the shared paging, sort, creation-date range and
 * prefix search (trading name or registration number), plus stage, KYB status, country,
 * organisation status and feature.
 */
@Getter
@SuperBuilder
public class MerchantListFilter extends ListFilter {
    private final String stage;
    private final String kybStatus;
    private final String countryCode;
    /** {@code organisation.status}: {@code ACTIVE}, {@code SUSPENDED} or {@code CLOSED}. */
    private final String status;
    /** Merchants that have this feature, in any status. */
    private final MerchantFeature feature;

    /** The board filters by search text and country; paging is handled per column. */
    public static MerchantListFilter forBoard(final String search, final String countryCode) {
        return builder().search(search).countryCode(countryCode).build();
    }
}

package com.stride.onboarding.merchant.dto;

import java.time.Instant;

/**
 * {@code GET /merchants}' query parameters. The controller has already checked {@code page} and
 * {@code pageSize}; the service checks {@code stage} and {@code sortField}.
 */
public record MerchantListFilter(
        String stage,
        String kybStatus,
        String countryCode,
        Instant from,
        Instant to,
        String search,
        int page,
        int pageSize,
        String sortField,
        boolean sortDescending) {

    /** The board only filters by search text and country. */
    public static MerchantListFilter forBoard(final String search, final String countryCode) {
        return new MerchantListFilter(null, null, countryCode, null, null, search, 1, 1, null, true);
    }
}

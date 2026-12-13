package com.stride.identity.merchant.dto;

import java.time.Instant;
import lombok.Builder;
import lombok.Value;
import lombok.experimental.Accessors;

/** Internal, named filters for the merchant list and board queries. */
@Value
@Builder
@Accessors(fluent = true)
public class MerchantListFilter {
    String stage;
    String kybStatus;
    String countryCode;
    Instant from;
    Instant to;
    String search;
    int page;
    int pageSize;
    String sortField;
    boolean sortDescending;

    /** The board filters by search text and country; paging is handled per column. */
    public static MerchantListFilter forBoard(String search, String countryCode) {
        return builder().search(search).countryCode(countryCode).build();
    }
}

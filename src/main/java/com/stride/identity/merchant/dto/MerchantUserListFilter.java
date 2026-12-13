package com.stride.identity.merchant.dto;

import com.stride.identity.shared.dto.ListFilter;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

/**
 * A merchant's user list filters: the shared paging, sort, creation-date range and username prefix
 * search, plus membership status.
 */
@Getter
@SuperBuilder
public class MerchantUserListFilter extends ListFilter {
    private final String status;
}

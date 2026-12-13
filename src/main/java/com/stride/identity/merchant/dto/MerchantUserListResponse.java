package com.stride.identity.merchant.dto;

import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Getter;

/**
 * One page of a merchant's users, the roles a user may be given, and how many of the merchant's
 * users (whatever the filter) have each membership status.
 */
@Getter
@Builder
public class MerchantUserListResponse {
    private final List<MerchantUserResponse> items;
    private final int page;
    private final int pageSize;
    private final long totalItems;
    private final int totalPages;
    private final Map<String, Long> totals;
    private final List<RoleOptionResponse> roles;
}

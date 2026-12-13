package com.stride.identity.merchant.dto;

import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Getter;

/**
 * One page of a merchant's API clients, the roles a client may be given, and how many of the
 * merchant's clients (whatever the filter) have each status.
 */
@Getter
@Builder
public class ApiClientListResponse {
    private final List<ApiClientResponse> items;
    private final int page;
    private final int pageSize;
    private final long totalItems;
    private final int totalPages;
    private final Map<String, Long> totals;
    private final List<RoleOptionResponse> roles;
}

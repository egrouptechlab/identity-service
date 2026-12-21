package com.stride.identity.merchant.dto;

import com.stride.identity.shared.dto.ListFilter;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

/**
 * A merchant's API client list filters: the shared paging, sort, creation-date range and prefix
 * search (name or client key), plus status and environment.
 */
@Getter
@SuperBuilder
public class ApiClientListFilter extends ListFilter {
    private final String status;
    private final String environment;
}

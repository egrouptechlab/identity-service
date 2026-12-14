package com.stride.identity.user;

import com.stride.identity.shared.dto.ListFilter;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

/**
 * The user directory's filters: the shared paging, sort, creation-date range and username prefix
 * search, plus account status.
 */
@Getter
@SuperBuilder
public class UserListFilter extends ListFilter {
    private final String status;
}

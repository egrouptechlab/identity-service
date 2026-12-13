package com.stride.identity.staff;

import com.stride.identity.shared.dto.ListFilter;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

/**
 * The staff directory's filters: the shared paging, sort, creation-date range and username prefix
 * search, plus account status.
 */
@Getter
@SuperBuilder
public class StaffListFilter extends ListFilter {
    private final String status;
}

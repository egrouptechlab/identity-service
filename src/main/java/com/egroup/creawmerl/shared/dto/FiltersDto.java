package com.egroup.creawmerl.shared.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * List query parameters bound with {@code @ModelAttribute}: {@code page} (1-based, default 1, at most
 * 1,000,000 so the row offset fits an int), {@code pageSize} (1–100, default 20), {@code search}
 * (case-insensitive, on the resource's text fields) and {@code status} (exact match). Rows come back
 * in id order.
 */
@Getter
@Setter
public class FiltersDto extends PagedFiltersDto {

    private String status;
    private boolean includeDeleted;

    public FiltersDto() {
        super();
    }

    public FiltersDto(final Integer page, final Integer pageSize, final String search, final String status) {
        super(page, pageSize, search);
        this.status = status;
    }
}

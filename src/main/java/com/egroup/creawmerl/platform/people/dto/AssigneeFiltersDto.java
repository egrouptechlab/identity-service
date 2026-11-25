package com.egroup.creawmerl.platform.people.dto;

import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import java.beans.ConstructorProperties;

/**
 * The query parameters of an assignee list: an optional {@code search} on the name, and paging.
 * Without {@code pageSize} the whole list is one page, which the portal's forms rely on; the app
 * always sends one.
 */
public class AssigneeFiltersDto extends PagedFiltersDto {

    @ConstructorProperties({"page", "pageSize", "search"})
    public AssigneeFiltersDto(final Integer page, final Integer pageSize, final String search) {
        super(null);
        setPage(page);
        setPageSize(pageSize);
        setSearch(search);
    }
}

package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import lombok.Getter;
import lombok.Setter;

/** The filters of {@code GET /grants}: paging, {@code status}, {@code projectId}, and {@code facet=status} for the counts. */
@Getter
@Setter
public class GrantApplicationFiltersDto extends PagedFiltersDto {

    /** The one facet the list counts. */
    public static final String STATUS_FACET = "status";

    private GrantApplicationStatus status;
    private Integer projectId;
    private String facet;

}

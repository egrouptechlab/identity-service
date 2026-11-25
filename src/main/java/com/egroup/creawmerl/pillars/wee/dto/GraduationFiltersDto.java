package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.pillars.wee.model.GraduationStatus;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import lombok.Getter;
import lombok.Setter;

/** The filters of {@code GET /pillars/wee/graduations}: paging and {@code graduationStatus}. */
@Getter
@Setter
public class GraduationFiltersDto extends PagedFiltersDto {

    private GraduationStatus graduationStatus;

}

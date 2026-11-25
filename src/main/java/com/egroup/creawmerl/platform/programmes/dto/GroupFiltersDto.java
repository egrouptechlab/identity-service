package com.egroup.creawmerl.platform.programmes.dto;

import com.egroup.creawmerl.platform.programmes.model.GroupApprovalStatus;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class GroupFiltersDto extends PagedFiltersDto {
    private GroupApprovalStatus approvalStatus;
}

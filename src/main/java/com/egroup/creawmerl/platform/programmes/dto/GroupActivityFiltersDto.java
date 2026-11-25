package com.egroup.creawmerl.platform.programmes.dto;

import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class GroupActivityFiltersDto extends PagedFiltersDto {
    @Pattern(regexp = "SRHR_GROUP_SESSION|WEE_TRAINING_SESSION|GROUP_ATTENDANCE") private String formCode;
}

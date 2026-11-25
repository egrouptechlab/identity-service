package com.egroup.creawmerl.platform.programmes.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class GroupActivityResultDto<T> {
    private final GroupActivityRecordDto<T> record;
    private final boolean created;
}

package com.egroup.creawmerl.platform.programmes.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ProgrammeGroupResultDto {
    private final ProgrammeGroupResponseDto group;
    private final boolean created;
}

package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class SummaryPillarDto {
    private final Integer id;
    private final String code;
    private final String name;
    private final Integer leadUserId;
    private final String leadName;
    private final String status;
}

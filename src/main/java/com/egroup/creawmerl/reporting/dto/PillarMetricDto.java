package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class PillarMetricDto {
    private final String code;
    private final long value;
}

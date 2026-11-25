package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class SummaryEnrollmentsDto {
    private final long total;
    private final long active;
    private final List<String> counties;
}

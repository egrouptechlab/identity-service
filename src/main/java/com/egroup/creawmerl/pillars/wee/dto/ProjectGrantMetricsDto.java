package com.egroup.creawmerl.pillars.wee.dto;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.math.BigDecimal;

/** Internal aggregate value returned by the project metrics query. */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class ProjectGrantMetricsDto {

    private final Integer projectId;

    private final long applicationsCount;

    private final long awardsCount;

    private final BigDecimal awardedTotal;

    private final BigDecimal disbursedTotal;

    private final long overdueReportsCount;
}

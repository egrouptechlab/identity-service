package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Builder
public class ProjectCardDto {
    private final Integer id;
    private final String name;
    private final Integer pillarId;
    private final String donorName;
    private final LocalDate endDate;
    private final long applicationsCount;
    private final BigDecimal awardedTotal;
    private final long reportsOverdue;
}

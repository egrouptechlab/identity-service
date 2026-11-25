package com.egroup.creawmerl.reporting.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProjectResponseDto {

    private Integer id;
    private Instant createdAt;
    private Instant updatedAt;
    private String status;
    private String statusDescription;

    @JsonProperty("isDeleted")
    private boolean deleted;

    private Integer pillarId;
    private String pillarName;
    private String name;
    private String notes;
    private Integer donorId;
    private String donorName;
    private LocalDate startDate;
    private LocalDate endDate;
    private long applicationsCount;
    private long awardsCount;
    private BigDecimal awardedTotal;
    private BigDecimal disbursedTotal;
    private long reportsOverdue;
}

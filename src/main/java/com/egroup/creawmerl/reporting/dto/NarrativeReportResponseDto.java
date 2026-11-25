package com.egroup.creawmerl.reporting.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class NarrativeReportResponseDto {

    private Integer id;
    private Instant createdAt;
    private Instant updatedAt;
    private String status;
    private String statusDescription;

    @JsonProperty("isDeleted")
    private boolean deleted;

    private Integer projectId;
    private LocalDate reportingPeriodStart;
    private LocalDate reportingPeriodEnd;
    private LocalDate submittedDate;
    private String reportStatus;
    private String notes;
}

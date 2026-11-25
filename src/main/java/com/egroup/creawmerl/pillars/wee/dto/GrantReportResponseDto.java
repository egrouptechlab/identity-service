package com.egroup.creawmerl.pillars.wee.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.Builder;

import java.time.Instant;
import java.time.LocalDate;

@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class GrantReportResponseDto {
    private Integer id;
    private Instant createdAt;
    private Instant updatedAt;
    private String status;
    private String statusDescription;
    @JsonProperty("isDeleted") private boolean deleted;
    private Integer grantAwardId;
    private LocalDate reportingPeriodStart;
    private LocalDate reportingPeriodEnd;
    private LocalDate dueDate;
    private LocalDate submittedDate;
    private Integer documentId;
    private String notes;
}

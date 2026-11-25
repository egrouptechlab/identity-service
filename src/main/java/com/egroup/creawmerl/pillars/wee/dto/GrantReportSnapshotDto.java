package com.egroup.creawmerl.pillars.wee.dto;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;

/** Cross-module report snapshot; reporting assembles the calendar response. */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class GrantReportSnapshotDto {

    private final Integer id;

    private final Integer grantAwardId;

    private final Integer applicationId;

    private final Integer projectId;

    private final LocalDate reportingPeriodStart;

    private final LocalDate reportingPeriodEnd;

    private final LocalDate dueDate;

    private final LocalDate submittedDate;

    private final Integer documentId;

    private final String notes;
}

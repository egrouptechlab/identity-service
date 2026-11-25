package com.egroup.creawmerl.reporting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Builder(toBuilder = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReportCalendarRowDto {

    private String key;
    private Integer id;
    private String type;
    private Integer applicationId;
    private String title;
    private String project;
    private Integer pillarId;
    private String pillar;
    private Integer ownerId;
    private String ownerName;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private LocalDate dueDate;
    private String status;
    private LocalDate submittedDate;
    private Integer documentId;
}

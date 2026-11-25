package com.egroup.creawmerl.reporting.mapper;

import com.egroup.creawmerl.pillars.wee.dto.GrantReportSnapshotDto;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.reporting.dto.ReportCalendarRowDto;
import com.egroup.creawmerl.reporting.model.NarrativeReport;
import com.egroup.creawmerl.reporting.model.ReportStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Maps narrative and grant reports to the shared calendar row shape. */
@Component
public class ReportCalendarMapper {

    public ReportCalendarRowDto toRow(final NarrativeReport report, final ProjectSnapshotDto project,
                                      final LocalDate today) {
        return ReportCalendarRowDto.builder()
                .key("narrative-" + report.getId())
                .id(report.getId())
                .type("narrative")
                .title(report.getNotes())
                .project(project.getName())
                .pillarId(project.getPillarId())
                .periodStart(report.getReportingPeriodStart())
                .periodEnd(report.getReportingPeriodEnd())
                .dueDate(report.getReportingPeriodEnd())
                .status(calculateStatus(report.getSubmittedDate(), report.getReportingPeriodEnd(), today))
                .submittedDate(report.getSubmittedDate())
                .build();
    }

    public ReportCalendarRowDto toRow(final GrantReportSnapshotDto report, final ProjectSnapshotDto project,
                                      final LocalDate today) {
        int quarter = (report.getReportingPeriodEnd().getMonthValue() - 1) / 3 + 1;
        return ReportCalendarRowDto.builder()
                .key("grant-" + report.getId())
                .id(report.getId())
                .type("grant")
                .applicationId(report.getApplicationId())
                .title("Q" + quarter + " report")
                .project(project.getName())
                .pillarId(project.getPillarId())
                .periodStart(report.getReportingPeriodStart())
                .periodEnd(report.getReportingPeriodEnd())
                .dueDate(report.getDueDate())
                .status(calculateStatus(report.getSubmittedDate(), report.getDueDate(), today))
                .submittedDate(report.getSubmittedDate())
                .documentId(report.getDocumentId())
                .build();
    }

    private static String calculateStatus(final LocalDate submittedDate, final LocalDate dueDate,
                                           final LocalDate today) {
        if (submittedDate != null) return ReportStatus.SUBMITTED.value();
        return dueDate.isBefore(today) ? ReportStatus.OVERDUE.value() : ReportStatus.PENDING.value();
    }
}

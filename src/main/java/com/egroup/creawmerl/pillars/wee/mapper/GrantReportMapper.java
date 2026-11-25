package com.egroup.creawmerl.pillars.wee.mapper;

import com.egroup.creawmerl.pillars.wee.dto.GrantReportResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantReportSnapshotDto;
import com.egroup.creawmerl.pillars.wee.model.GrantReport;
import jakarta.persistence.Tuple;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class GrantReportMapper {

    public GrantReportSnapshotDto toSnapshot(final Tuple row) {
        return GrantReportSnapshotDto.builder()
                .id(row.get("id", Integer.class))
                .grantAwardId(row.get("grantAwardId", Integer.class))
                .applicationId(row.get("applicationId", Integer.class))
                .projectId(row.get("projectId", Integer.class))
                .reportingPeriodStart(row.get("reportingPeriodStart", LocalDate.class))
                .reportingPeriodEnd(row.get("reportingPeriodEnd", LocalDate.class))
                .dueDate(row.get("dueDate", LocalDate.class))
                .submittedDate(row.get("submittedDate", LocalDate.class))
                .documentId(row.get("documentId", Integer.class))
                .notes(row.get("notes", String.class))
                .build();
    }

    public GrantReportResponseDto toDto(final GrantReport report) {
        return GrantReportResponseDto.builder()
                .id(report.getId())
                .createdAt(report.getCreatedAt())
                .updatedAt(report.getUpdatedAt())
                .status(report.getStatus())
                .statusDescription(report.getStatusDescription())
                .deleted(report.isDeleted())
                .grantAwardId(report.getGrantAwardId())
                .reportingPeriodStart(report.getReportingPeriodStart())
                .reportingPeriodEnd(report.getReportingPeriodEnd())
                .dueDate(report.getDueDate())
                .submittedDate(report.getSubmittedDate())
                .documentId(report.getDocumentId())
                .notes(report.getNotes())
                .build();
    }
}

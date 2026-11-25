package com.egroup.creawmerl.reporting.mapper;

import com.egroup.creawmerl.reporting.dto.NarrativeReportResponseDto;
import com.egroup.creawmerl.reporting.model.NarrativeReport;
import org.springframework.stereotype.Component;

@Component
public class NarrativeReportMapper {

    public NarrativeReportResponseDto toDto(final NarrativeReport report) {
        return NarrativeReportResponseDto.builder()
                .id(report.getId())
                .createdAt(report.getCreatedAt())
                .updatedAt(report.getUpdatedAt())
                .status(report.getStatus())
                .statusDescription(report.getStatusDescription())
                .deleted(report.isDeleted())
                .projectId(report.getProjectId())
                .reportingPeriodStart(report.getReportingPeriodStart())
                .reportingPeriodEnd(report.getReportingPeriodEnd())
                .submittedDate(report.getSubmittedDate())
                .reportStatus(report.getReportStatus())
                .notes(report.getNotes())
                .build();
    }
}

package com.egroup.creawmerl.reporting.mapper;

import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.reporting.dto.ProjectResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.ProjectGrantMetricsDto;
import org.springframework.stereotype.Component;

@Component
public class ProjectMapper {

    public ProjectResponseDto toDto(final ProjectSnapshotDto project, final String pillarName, final String donorName,
                                    final ProjectGrantMetricsDto metrics, final long narrativeReportsOverdue) {
        return ProjectResponseDto.builder()
                .id(project.getId())
                .createdAt(project.getCreatedAt())
                .updatedAt(project.getUpdatedAt())
                .status(project.getStatus())
                .statusDescription(project.getStatusDescription())
                .deleted(project.isDeleted())
                .pillarId(project.getPillarId())
                .pillarName(pillarName)
                .name(project.getName())
                .notes(project.getNotes())
                .donorId(project.getDonorId())
                .donorName(donorName)
                .startDate(project.getStartDate())
                .endDate(project.getEndDate())
                .applicationsCount(metrics.getApplicationsCount())
                .awardsCount(metrics.getAwardsCount())
                .awardedTotal(metrics.getAwardedTotal())
                .disbursedTotal(metrics.getDisbursedTotal())
                .reportsOverdue(metrics.getOverdueReportsCount() + narrativeReportsOverdue)
                .build();
    }
}

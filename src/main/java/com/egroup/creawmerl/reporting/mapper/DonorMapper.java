package com.egroup.creawmerl.reporting.mapper;

import com.egroup.creawmerl.reporting.dto.DonorResponseDto;
import com.egroup.creawmerl.reporting.dto.ProjectResponseDto;
import com.egroup.creawmerl.shared.model.RecordStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component("reportingDonorMapper")
public class DonorMapper {

    public DonorResponseDto toDto(final com.egroup.creawmerl.platform.projects.dto.DonorResponseDto donor, final List<ProjectResponseDto> projects,
                                  final boolean includeProjects) {
        List<ProjectResponseDto> visibleProjects = projects == null ? List.of() : projects;
        return DonorResponseDto.builder()
                .id(donor.getId())
                .createdAt(donor.getCreatedAt())
                .updatedAt(donor.getUpdatedAt())
                .status(donor.getStatus())
                .statusDescription(donor.getStatusDescription())
                .deleted(donor.isDeleted())
                .name(donor.getName())
                .notes(donor.getNotes())
                .projectsCount(visibleProjects.size())
                .activeProjectsCount(visibleProjects.stream().filter(p -> RecordStatus.ACTIVE.name().equals(p.getStatus())).count())
                .awardedTotal(visibleProjects.stream().map(ProjectResponseDto::getAwardedTotal)
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .projects(includeProjects ? visibleProjects : null)
                .build();
    }
}

package com.egroup.creawmerl.platform.projects.mapper;

import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.platform.projects.model.Project;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import org.springframework.stereotype.Component;

@Component("projectSnapshotMapper")
public class ProjectMapper {

    public ProjectSnapshotDto toDto(final Project project) {
        return ProjectSnapshotDto.builder()
                .id(project.getId()).pillarId(project.getPillarId()).name(project.getName())
                .donorId(project.getDonorId()).startDate(project.getStartDate()).endDate(project.getEndDate())
                .notes(project.getNotes()).status(project.getStatus()).statusDescription(project.getStatusDescription())
                .createdAt(project.getCreatedAt()).updatedAt(project.getUpdatedAt()).deleted(project.isDeleted())
                .build();
    }

    /** A {@code PROJECT} option in {@code /references}; {@code parentId} is the project's pillar. */
    public ReferenceListItemResponseDto toListItemDto(final Project project, final int order) {
        return ReferenceListItemResponseDto.builder()
                .id(project.getId())
                .label(project.getName())
                .order(order)
                .active(project.isActive())
                .parentId(project.getPillarId())
                .build();
    }
}

package com.egroup.creawmerl.reporting.service.project;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.projects.service.DonorService;
import com.egroup.creawmerl.platform.projects.dto.ProjectFiltersDto;
import com.egroup.creawmerl.reporting.dto.ProjectResponseDto;
import com.egroup.creawmerl.reporting.mapper.ProjectMapper;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.reporting.repository.NarrativeReportRepository;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.wee.dto.ProjectGrantMetricsDto;
import com.egroup.creawmerl.pillars.wee.service.ProjectGrantMetricsService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.reporting.service.access.ReportAccess;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectReadService {

    private final ProjectService projectService;
    private final ReportAccess access;
    private final ProjectMapper projectMapper;
    private final PillarService pillarService;
    private final DonorService donorQueryService;
    private final ProjectGrantMetricsService grantMetricsService;
    private final NarrativeReportRepository narrativeReportRepository;
    private final Clock clock;

    /** A page of the projects in pillars the caller may read, filtered. */
    public PaginatedResponseDto<ProjectResponseDto> listProjects(final ProjectFiltersDto filters) {
        PillarScope scope = access.findReadScope();
        Page<ProjectSnapshotDto> page = projectService.findWithFilters(filters, scope.all(), scope.pillarIds(), filters.toPageable());
        Map<Integer, ProjectResponseDto> responsesById = mapResponses(page.getContent());
        return PaginatedResponseDto.from(page, project -> responsesById.get(project.getId()));
    }

    /** One project; 404 when missing, deleted or in a pillar the caller can't read. */
    public ProjectResponseDto getProject(final Integer id) {
        ProjectSnapshotDto project = projectService.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        access.require(PermissionCode.REPORT_READ, project.getPillarId());
        return toResponse(project);
    }

    public List<ProjectResponseDto> listProjectsForDonor(final Integer donorId) {
        return listProjectsForDonors(List.of(donorId)).getOrDefault(donorId, List.of());
    }

    public Map<Integer, List<ProjectResponseDto>> listProjectsForDonors(final List<Integer> donorIds) {
        if (donorIds.isEmpty()) return Map.of();
        PillarScope scope = access.findReadScope();
        List<ProjectSnapshotDto> visibleProjects = projectService
                .findByDonorIdInAndDeletedFalseOrderByNameAscIdAsc(donorIds.stream().distinct().toList()).stream()
                .filter(project -> scope.includes(project.getPillarId()))
                .toList();
        Map<Integer, ProjectResponseDto> responsesById = mapResponses(visibleProjects);
        return visibleProjects.stream().collect(java.util.stream.Collectors.groupingBy(
                ProjectSnapshotDto::getDonorId,
                java.util.LinkedHashMap::new,
                java.util.stream.Collectors.mapping(project -> responsesById.get(project.getId()),
                        java.util.stream.Collectors.toList())));
    }

    /**
     * The pillar's active projects, ending soonest first (no end date last), at most {@code limit}. The caller
     * has checked the pillar.
     */
    public List<ProjectResponseDto> listEndingSoonest(final int pillarId, final int limit) {
        List<ProjectSnapshotDto> projects = projectService.findByDeletedFalseAndPillarId(pillarId).stream()
                .filter(project -> RecordStatus.ACTIVE.name().equals(project.getStatus()))
                .sorted(Comparator.comparing(ProjectSnapshotDto::getEndDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ProjectSnapshotDto::getId))
                .limit(limit)
                .toList();
        Map<Integer, ProjectResponseDto> responsesById = mapResponses(projects);
        return projects.stream().map(project -> responsesById.get(project.getId())).toList();
    }

    public ProjectResponseDto toResponse(final ProjectSnapshotDto project) {
        return mapResponses(List.of(project)).get(project.getId());
    }

    private Map<Integer, ProjectResponseDto> mapResponses(final List<ProjectSnapshotDto> projects) {
        List<Integer> projectIds = projects.stream().map(ProjectSnapshotDto::getId).toList();
        Map<Integer, ProjectGrantMetricsDto> grantMetrics =
                grantMetricsService.findForProjects(projectIds, LocalDate.now(clock));
        Map<Integer, Long> narrativeOverdue = projectIds.isEmpty() ? Map.of()
                : narrativeReportRepository.findOverdueCounts(projectIds, LocalDate.now(clock)).stream()
                .collect(java.util.stream.Collectors.toMap(row -> row.get("projectId", Integer.class),
                        row -> row.get("reportCount", Long.class)));
        Map<Integer, String> pillarNames = pillarService.findNamesById();
        Map<Integer, String> donorNames = donorQueryService.findNamesById(
                projects.stream().map(ProjectSnapshotDto::getDonorId).filter(java.util.Objects::nonNull).distinct().toList());
        return projects.stream().collect(java.util.stream.Collectors.toMap(ProjectSnapshotDto::getId, project ->
                projectMapper.toDto(project, pillarNames.get(project.getPillarId()),
                        project.getDonorId() == null ? null : donorNames.get(project.getDonorId()), grantMetrics.get(project.getId()),
                        narrativeOverdue.getOrDefault(project.getId(), 0L))));
    }
}

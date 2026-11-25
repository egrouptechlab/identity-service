package com.egroup.creawmerl.reporting.service.report;

import com.egroup.creawmerl.platform.pillar.dto.PillarSummaryDto;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.reporting.dto.PillarCatalogItemDto;
import com.egroup.creawmerl.reporting.dto.ProjectCatalogItemDto;
import com.egroup.creawmerl.reporting.dto.ReportAwardCatalogItemDto;
import com.egroup.creawmerl.reporting.dto.ReportCatalogDto;
import com.egroup.creawmerl.reporting.dto.ReportOwnerCatalogItemDto;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.pillars.wee.dto.GrantAwardCatalogSnapshotDto;
import com.egroup.creawmerl.pillars.wee.service.GrantAwardCatalogQueryService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.reporting.service.access.ReportAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportCatalogQueryService {

    private final ProjectService projectService;
    private final PillarService pillarService;
    private final UserDirectoryService userDirectoryService;
    private final GrantAwardCatalogQueryService awardCatalogQueryService;
    private final ReportAccess access;

    public ReportCatalogDto getCatalog() {
        Set<Integer> activePillarIds = pillarService.findActivePillarIds();
        PillarScope scope = access.findReadScope();
        List<ProjectSnapshotDto> activeProjects = findActiveProjects().stream()
                .filter(project -> activePillarIds.contains(project.getPillarId()) && scope.includes(project.getPillarId())).toList();
        Map<Integer, ProjectSnapshotDto> projectsById = new HashMap<>();
        activeProjects.forEach(project -> projectsById.put(project.getId(), project));

        List<ProjectCatalogItemDto> projects = mapProjects(projectsById.values());
        List<PillarCatalogItemDto> pillars = findPillars(projectsById.values());
        List<ReportOwnerCatalogItemDto> owners = findOwners(pillars);
        List<ReportAwardCatalogItemDto> awards = findAwards(activeProjects, projectsById);
        return new ReportCatalogDto(projects, pillars, owners, awards);
    }

    private List<ProjectCatalogItemDto> mapProjects(final Collection<ProjectSnapshotDto> projects) {
        return projects.stream()
                .sorted(Comparator.comparing(ProjectSnapshotDto::getName, String.CASE_INSENSITIVE_ORDER).thenComparing(ProjectSnapshotDto::getId))
                .map(project -> new ProjectCatalogItemDto(project.getId(), project.getPillarId(),
                        project.getName(), project.getDonorId()))
                .toList();

    }

    private List<PillarCatalogItemDto> findPillars(final Collection<ProjectSnapshotDto> projects) {
        Set<Integer> allowedPillarIds = projects.stream().map(ProjectSnapshotDto::getPillarId)
                .collect(java.util.stream.Collectors.toSet());
        Map<Integer, Integer> leadIds = pillarService.findLeadUserIdsById();
        return pillarService.listActivePillarSummaries().stream()
                .filter(pillar -> allowedPillarIds.contains(pillar.getId()))
                .sorted(Comparator.comparing(PillarSummaryDto::getId))
                .map(pillar -> new PillarCatalogItemDto(pillar.getId(), pillar.getName(), leadIds.get(pillar.getId())))
                .toList();
    }

    private List<ReportOwnerCatalogItemDto> findOwners(final List<PillarCatalogItemDto> pillars) {
        Collection<Integer> ownerIds = pillars.stream().map(PillarCatalogItemDto::getLeadUserId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        Map<Integer, String> ownerNames = userDirectoryService.findFullNames(ownerIds);
        return ownerNames.entrySet().stream()
                .map(entry -> new ReportOwnerCatalogItemDto(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing((ReportOwnerCatalogItemDto owner) -> owner.getName(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(owner -> owner.getId()))
                .toList();

    }

    private List<ReportAwardCatalogItemDto> findAwards(final List<ProjectSnapshotDto> grantProjects,
                                                      final Map<Integer, ProjectSnapshotDto> projectsById) {
        List<Integer> grantProjectIds = grantProjects.stream().map(ProjectSnapshotDto::getId).toList();
        return awardCatalogQueryService.listReportableAwards(grantProjectIds).stream()
                .map(snapshot -> new ReportAwardCatalogItemDto(snapshot.id(), snapshot.applicationId(),
                        snapshot.projectId(), projectPillar(snapshot, projectsById)))
                .toList();
    }

    private List<ProjectSnapshotDto> findActiveProjects() {
        return projectService.findByDeletedFalse().stream().filter(ProjectSnapshotDto::isActive).toList();
    }

    private static Integer projectPillar(final GrantAwardCatalogSnapshotDto snapshot,
                                         final Map<Integer, ProjectSnapshotDto> projectsById) {
        return projectsById.get(snapshot.projectId()).getPillarId();
    }
}

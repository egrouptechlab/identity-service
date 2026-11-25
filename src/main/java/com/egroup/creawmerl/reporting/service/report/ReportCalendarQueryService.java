package com.egroup.creawmerl.reporting.service.report;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.reporting.dto.ReportCalendarFiltersDto;
import com.egroup.creawmerl.reporting.dto.ReportCalendarPageDto;
import com.egroup.creawmerl.reporting.dto.ReportCalendarRowDto;
import com.egroup.creawmerl.reporting.mapper.ReportCalendarMapper;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.reporting.repository.NarrativeReportRepository;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.reporting.model.ReportStatus;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.pillars.wee.service.GrantReportQueryService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.reporting.service.access.ReportAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import static com.egroup.creawmerl.shared.util.MapUtils.indexBy;

/** Combines report snapshots; facets ignore only the selected status filter. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportCalendarQueryService {

    private final ProjectService projectService;
    private final NarrativeReportRepository narrativeReportRepository;
    private final GrantReportQueryService grantReportQueryService;
    private final PillarService pillarService;
    private final UserDirectoryService userDirectoryService;
    private final Clock clock;
    private final ReportAccess access;
    private final ReportCalendarMapper calendarMapper;

    public ReportCalendarPageDto getCalendar(final ReportCalendarFiltersDto filters) {
        validateFilters(filters);
        List<ProjectSnapshotDto> projects = findProjects(filters.getPillarId());
        List<ReportCalendarRowDto> rows = loadCalendarRows(projects);
        List<ReportCalendarRowDto> filtered = addNames(rows).stream()
                .filter(row -> filters.getOwnerId() == null || filters.getOwnerId().equals(row.getOwnerId()))
                .filter(row -> matchesSearch(row, filters.getSearch()))
                .toList();
        Map<String, Map<String, Long>> facets = filters.getFacet() == null
                ? null : Map.of("status", countStatuses(filtered));
        List<ReportCalendarRowDto> matchingRows = filtered.stream()
                .filter(row -> filters.getStatus() == null || filters.getStatus().equals(row.getStatus()))
                .sorted(Comparator.comparing((ReportCalendarRowDto row) -> row.getDueDate())
                        .thenComparing(row -> row.getType())
                        .thenComparing(row -> row.getId()))
                .toList();
        return paginate(matchingRows, filters, facets);
    }

    private List<ReportCalendarRowDto> loadCalendarRows(final List<ProjectSnapshotDto> projects) {
        Map<Integer, ProjectSnapshotDto> projectsById = indexBy(projects, ProjectSnapshotDto::getId);
        LocalDate today = LocalDate.now(clock);
        List<ReportCalendarRowDto> rows = new ArrayList<>();
        if (!projects.isEmpty()) {
            List<Integer> projectIds = projects.stream().map(ProjectSnapshotDto::getId).toList();
            narrativeReportRepository.findByProjectIdInAndDeletedFalseAndStatus(projectIds, RecordStatus.ACTIVE.name())
                    .stream().map(report -> calendarMapper.toRow(report, projectsById.get(report.getProjectId()), today)).forEach(rows::add);
            grantReportQueryService.listCalendarSnapshots(projectIds).stream()
                    .map(report -> calendarMapper.toRow(report, projectsById.get(report.getProjectId()), today)).forEach(rows::add);
        }

        return rows;
    }

    private ReportCalendarPageDto paginate(final List<ReportCalendarRowDto> pageRows,
                                           final ReportCalendarFiltersDto filters,
                                           final Map<String, Map<String, Long>> facets) {
        int page = filters.getPage();
        int pageSize = filters.getPageSize();
        int start = Math.min((page - 1) * pageSize, pageRows.size());
        int end = Math.min(start + pageSize, pageRows.size());
        int totalPages = pageRows.isEmpty() ? 0 : (pageRows.size() + pageSize - 1) / pageSize;
        return new ReportCalendarPageDto(pageRows.subList(start, end), page, pageSize, pageRows.size(), totalPages, facets);
    }

    /** The projects in pillars the caller may read, in the one asked for when it is set. */
    private List<ProjectSnapshotDto> findProjects(final Integer pillarId) {
        PillarScope scope = access.findReadScope();
        List<ProjectSnapshotDto> projects = pillarId != null ? projectService.findByDeletedFalseAndPillarId(pillarId)
                : projectService.findByDeletedFalse();
        return projects.stream().filter(project -> scope.includes(project.getPillarId())).toList();
    }

    private List<ReportCalendarRowDto> addNames(final List<ReportCalendarRowDto> rows) {
        Map<Integer, String> pillarNames = pillarService.findNamesById();
        Map<Integer, Integer> ownerIdsByPillar = pillarService.findLeadUserIdsById();
        Collection<Integer> ownerIds = rows.stream().map(ReportCalendarRowDto::getPillarId)
                .map(ownerIdsByPillar::get).filter(java.util.Objects::nonNull).distinct().toList();
        Map<Integer, String> ownerNames = userDirectoryService.findFullNames(ownerIds);
        return rows.stream().map(row -> {
            Integer ownerId = ownerIdsByPillar.get(row.getPillarId());
            return row.toBuilder()
                    .pillar(pillarNames.get(row.getPillarId())).ownerId(ownerId)
                    .ownerName(ownerId == null ? null : ownerNames.get(ownerId))
                    .build();
        }).toList();
    }

    private static boolean matchesSearch(final ReportCalendarRowDto row, final String search) {
        if (search == null) return true;
        String needle = search.toLowerCase(Locale.ROOT);
        return contains(row.getTitle(), needle) || contains(row.getProject(), needle) || contains(row.getPillar(), needle)
                || contains(row.getOwnerName(), needle);
    }

    private static boolean contains(final String value, final String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static Map<String, Long> countStatuses(final List<ReportCalendarRowDto> rows) {
        Map<String, Long> counts = new TreeMap<>();
        rows.forEach(row -> counts.merge(row.getStatus(), 1L, Long::sum));
        return counts;
    }

    private static void validateFilters(final ReportCalendarFiltersDto filters) {
        if (filters.getStatus() != null
                && java.util.Arrays.stream(ReportStatus.values()).noneMatch(status -> status.value().equals(filters.getStatus()))) {
            throw ValidationException.field("status", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        if (filters.getFacet() != null && !"status".equals(filters.getFacet())) {
            throw ValidationException.field("facet", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
    }
}

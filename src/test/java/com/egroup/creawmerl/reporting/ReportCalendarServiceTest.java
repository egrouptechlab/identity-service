package com.egroup.creawmerl.reporting;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.reporting.dto.*;
import com.egroup.creawmerl.reporting.model.NarrativeReport;
import com.egroup.creawmerl.reporting.mapper.ReportCalendarMapper;
import com.egroup.creawmerl.reporting.repository.NarrativeReportRepository;
import com.egroup.creawmerl.reporting.service.report.*;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.pillars.wee.dto.GrantReportSnapshotDto;
import com.egroup.creawmerl.pillars.wee.service.GrantReportQueryService;
import com.egroup.creawmerl.reporting.service.access.ReportAccess;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.security.PermissionCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ReportCalendarServiceTest {
    private final ProjectService projects = mock(ProjectService.class);
    private final NarrativeReportRepository narratives = mock(NarrativeReportRepository.class);
    private final GrantReportQueryService grants = mock(GrantReportQueryService.class);
    private final PillarService pillars = mock(PillarService.class);
    private final UserDirectoryService users = mock(UserDirectoryService.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-10-25T00:00:00Z"), ZoneOffset.UTC);
    private final PermissionEvaluator permissions = mock(PermissionEvaluator.class);
    private final ReportCalendarQueryService calendar =
            new ReportCalendarQueryService(projects, narratives, grants, pillars, users, clock, new ReportAccess(permissions),
                    new ReportCalendarMapper());

    @BeforeEach
    void setUp() {
        when(permissions.findPillarsWith(PermissionCode.REPORT_READ)).thenReturn(PillarScope.ALL);
        when(projects.findByDeletedFalse()).thenReturn(List.of(project(1, 3), project(2, 4)));
        when(pillars.findNamesById()).thenReturn(Map.of(3, "SRHR", 4, "WEE"));
        when(pillars.findLeadUserIdsById()).thenReturn(Map.of(3, 7, 4, 8));
        when(users.findFullNames(any())).thenReturn(Map.of(7, "SRHR lead", 8, "WEE lead"));
        when(narratives.findByProjectIdInAndDeletedFalseAndStatus(anyList(), eq("ACTIVE"))).thenReturn(List.of(
                narrative(1, 1, "Overdue story", LocalDate.of(2026, 10, 24), null),
                narrative(2, 1, "Due today", LocalDate.of(2026, 10, 25), null),
                narrative(3, 2, "Delivered", LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 20))));
        when(grants.listCalendarSnapshots(anyList())).thenReturn(List.of(GrantReportSnapshotDto.builder()
                .id(4)
                .grantAwardId(10)
                .applicationId(11)
                .projectId(2)
                .reportingPeriodStart(LocalDate.of(2026, 7, 1))
                .reportingPeriodEnd(LocalDate.of(2026, 9, 30))
                .dueDate(LocalDate.of(2026, 10, 31))
                .documentId(12)
                .build()));
    }

    @Test
    void computesNarrativeAndGrantStatusesOwnersAndOrdering() {
        var result = calendar.getCalendar(filters(null, null, null, null, null));
        assertThat(result.getItems()).extracting(ReportCalendarRowDto::getKey)
                .containsExactly("narrative-3", "narrative-1", "narrative-2", "grant-4");
        assertThat(result.getItems()).extracting(ReportCalendarRowDto::getStatus)
                .containsExactly("submitted", "overdue", "pending", "pending");
        assertThat(result.getItems().getLast()).satisfies(grant -> {
            assertThat(grant.getTitle()).isEqualTo("Q3 report");
            assertThat(grant.getOwnerId()).isEqualTo(8);
            assertThat(grant.getOwnerName()).isEqualTo("WEE lead");
            assertThat(grant.getDocumentId()).isEqualTo(12);
            assertThat(grant.getApplicationId()).isEqualTo(11);
        });
    }

    @Test
    void facetsIgnoreOnlyTheStatusFilterAndPaginationHappensAfterFiltering() {
        var result = calendar.getCalendar(new ReportCalendarFiltersDto(2, 1, null, null, "pending", null, "status"));
        assertThat(result.getTotalItems()).isEqualTo(2);
        assertThat(result.getItems()).extracting(ReportCalendarRowDto::getKey).containsExactly("grant-4");
        assertThat(result.getFacets()).containsEntry("status", Map.of("pending", 2L, "overdue", 1L, "submitted", 1L));
        var ownerAndSearch = calendar.getCalendar(filters(null, 7, null, "story", "status"));
        assertThat(ownerAndSearch.getItems()).hasSize(1);
        assertThat(ownerAndSearch.getFacets().get("status")).isEqualTo(Map.of("overdue", 1L));
    }

    @Test
    void explicitPillarFilterSelectsRows() {
        when(projects.findByDeletedFalseAndPillarId(4)).thenReturn(List.of(project(2, 4)));
        when(narratives.findByProjectIdInAndDeletedFalseAndStatus(List.of(2), "ACTIVE")).thenReturn(List.of(
                narrative(3, 2, "Delivered", LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 20))));
        when(grants.listCalendarSnapshots(List.of(2))).thenReturn(List.of());

        assertThat(calendar.getCalendar(filters(4, null, null, null, null)).getItems())
                .extracting(ReportCalendarRowDto::getKey).containsExactly("narrative-3");
        verify(projects).findByDeletedFalseAndPillarId(4);
        verify(grants).listCalendarSnapshots(List.of(2));
    }

    @Test
    void aOnePillarReaderSeesOnlyThatPillarsReports() {
        when(permissions.findPillarsWith(PermissionCode.REPORT_READ)).thenReturn(new PillarScope(false, java.util.Set.of(4)));
        when(narratives.findByProjectIdInAndDeletedFalseAndStatus(List.of(2), "ACTIVE")).thenReturn(List.of(
                narrative(3, 2, "Delivered", LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 20))));
        when(grants.listCalendarSnapshots(List.of(2))).thenReturn(List.of());

        assertThat(calendar.getCalendar(filters(null, null, null, null, null)).getItems())
                .extracting(ReportCalendarRowDto::getKey).containsExactly("narrative-3");
        verify(grants).listCalendarSnapshots(List.of(2));
    }

    @Test
    void aPillarWithoutALeadDoesNotBreakCalendarReads() {
        when(pillars.findLeadUserIdsById()).thenReturn(Map.of());
        when(users.findFullNames(any())).thenReturn(Map.of());
        assertThat(calendar.getCalendar(filters(null, null, null, null, null)).getItems())
                .allSatisfy(row -> assertThat(row.getOwnerId()).isNull());
    }

    @Test
    void rejectsUnsupportedStatusesAndFacets() {
        assertThatThrownBy(() -> calendar.getCalendar(filters(null, null, "invalid", null, null)))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> calendar.getCalendar(filters(null, null, null, null, "owner")))
                .isInstanceOf(ValidationException.class);
    }

    private ReportCalendarFiltersDto filters(Integer pillar, Integer owner, String status, String search, String facet) {
        return new ReportCalendarFiltersDto(null, null, pillar, owner, status, search, facet);
    }

    private ProjectSnapshotDto project(int id, int pillar) {
        return ProjectSnapshotDto.builder().id(id).pillarId(pillar).name("Project " + id).status("ACTIVE").build();
    }

    private NarrativeReport narrative(int id, int project, String title, LocalDate dueDate, LocalDate submitted) {
        NarrativeReport report = new NarrativeReport();
        report.setId(id); report.setProjectId(project); report.setNotes(title);
        report.setReportingPeriodStart(LocalDate.of(2026, 7, 1)); report.setReportingPeriodEnd(dueDate);
        report.setSubmittedDate(submitted);
        return report;
    }
}

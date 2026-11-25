package com.egroup.creawmerl.reporting;

import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.projects.dto.*;
import com.egroup.creawmerl.platform.projects.service.DonorService;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.reporting.mapper.ProjectMapper;
import com.egroup.creawmerl.reporting.repository.NarrativeReportRepository;
import com.egroup.creawmerl.reporting.service.project.ProjectReadService;
import com.egroup.creawmerl.reporting.service.project.ProjectUpdateService;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.pillars.wee.dto.ProjectGrantMetricsDto;
import com.egroup.creawmerl.pillars.wee.service.ProjectGrantMetricsService;
import com.egroup.creawmerl.reporting.service.access.ReportAccess;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ProjectServiceTest {
    private final ProjectService projects = mock(ProjectService.class);
    private final PermissionEvaluator permissions = mock(PermissionEvaluator.class);
    private final PillarService pillars = mock(PillarService.class);
    private final DonorService donors = mock(DonorService.class);
    private final ProjectGrantMetricsService metrics = mock(ProjectGrantMetricsService.class);
    private final NarrativeReportRepository narratives = mock(NarrativeReportRepository.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-10-25T00:00:00Z"), ZoneOffset.UTC);
    private final ReportAccess access = new ReportAccess(permissions);
    private final ProjectReadService reads = new ProjectReadService(projects, access, new ProjectMapper(),
            pillars, donors, metrics, narratives, clock);
    private final ProjectUpdateService updates = new ProjectUpdateService(projects, reads, access, pillars, donors, metrics);

    @BeforeEach
    void setUp() {
        when(permissions.findPillarsWith(any())).thenReturn(PillarScope.ALL);
        when(permissions.holds(any(), anyInt())).thenReturn(true);
        when(pillars.isActive(3)).thenReturn(true);
        when(pillars.findNamesById()).thenReturn(Map.of(3, "SRHR"));
        when(donors.findNamesById(any())).thenReturn(Map.of(8, "Local Fund"));
        when(projects.saveAndFlush(any())).thenAnswer(invocation -> {
            ProjectSnapshotDto value = invocation.getArgument(0);
            value.setId(7);
            if (value.getStatus() == null) value.setStatus("ACTIVE");
            return value;
        });
        when(metrics.findForProjects(anyList(), any())).thenReturn(Map.of(7,
                ProjectGrantMetricsDto.builder()
                        .projectId(7)
                        .applicationsCount(0)
                        .awardsCount(0)
                        .awardedTotal(BigDecimal.ZERO)
                        .disbursedTotal(BigDecimal.ZERO)
                        .overdueReportsCount(0)
                        .build()));
    }

    @Test
    void createsAndReadsProjects() {
        var result = updates.createProject(new CreateProjectDto(3, "Youth programme", 8,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), "  notes  "));
        assertThat(result.getPillarName()).isEqualTo("SRHR");
        assertThat(result.getDonorName()).isEqualTo("Local Fund");
        assertThat(result.getNotes()).isEqualTo("notes");
        assertThat(result.getApplicationsCount()).isZero();
        assertThat(result.getAwardedTotal()).isEqualByComparingTo(BigDecimal.ZERO);
        ProjectSnapshotDto project = snapshot();
        when(projects.findByIdAndDeletedFalse(7)).thenReturn(Optional.of(project));
        assertThat(reads.getProject(7).getId()).isEqualTo(7);
        when(projects.findWithFilters(any(), anyBoolean(), anyCollection(), any())).thenReturn(new PageImpl<>(List.of(project)));
        assertThat(reads.listProjects(new ProjectFiltersDto(null, null, "youth", null, 3, null)).items()).hasSize(1);
    }

    @Test
    void validatesProjectUniquenessAndDates() {
        when(projects.existsByPillarIdAndNameIgnoreCase(3, "Youth")).thenReturn(true);
        assertThatThrownBy(() -> updates.createProject(new CreateProjectDto(3, "Youth", null, null, null, null)))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> updates.createProject(new CreateProjectDto(3, "Other", null,
                LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 1), null))).isInstanceOf(ValidationException.class);
        verify(projects, never()).saveAndFlush(any());
    }

    @Test
    void updatesAndDeletesProject() {
        when(projects.findByIdAndDeletedFalse(7)).thenReturn(Optional.of(snapshot()));
        assertThat(updates.updateProject(7, new UpdateProjectDto(null, null, null, null, null, "", null, null))
                .getNotes()).isNull();
        assertThat(updates.deleteProject(7).isDeleted()).isTrue();
        verify(permissions).require(PermissionCode.REPORT_DELETE, 3);
    }

    @Test
    void projectsBelongToTheirPillar() {
        when(permissions.findPillarsWith(PermissionCode.REPORT_READ)).thenReturn(new PillarScope(false, java.util.Set.of(4)));
        when(permissions.holds(PermissionCode.REPORT_WRITE, 3)).thenReturn(false);
        when(projects.findWithFilters(any(), anyBoolean(), anyCollection(), any())).thenReturn(new PageImpl<>(List.of()));

        reads.listProjects(new ProjectFiltersDto(null, null, null, null, null, null));
        verify(projects).findWithFilters(any(), eq(false), eq(java.util.Set.of(4)), any());
        assertThatThrownBy(() -> updates.createProject(new CreateProjectDto(3, "Youth programme", null, null, null, null)))
                .isInstanceOf(com.egroup.creawmerl.shared.exception.ForbiddenException.class);
        verify(projects, never()).saveAndFlush(any());

        when(projects.findByIdAndDeletedFalse(7)).thenReturn(Optional.of(snapshot()));
        reads.getProject(7);
        verify(permissions).require(PermissionCode.REPORT_READ, 3);
    }

    @Test
    void protectsProjectsUsedByGrantApplications() {
        when(projects.findByIdAndDeletedFalse(7)).thenReturn(Optional.of(snapshot()));
        when(metrics.hasGrantApplications(7)).thenReturn(true);
        assertThatThrownBy(() -> updates.deleteProject(7))
                .isInstanceOf(ValidationException.class);
        verify(projects, never()).saveAndFlush(any());
    }

    @Test
    void clientPillarFilterIsPassedAsADataFilterNotAuthorizationScope() {
        var filters = new ProjectFiltersDto(null, null, null, null, 3, null);
        when(projects.findWithFilters(eq(filters), anyBoolean(), anyCollection(), any())).thenReturn(new PageImpl<>(List.of(snapshot())));
        assertThat(reads.listProjects(filters).items()).hasSize(1);
        verify(projects).findWithFilters(eq(filters), eq(true), anyCollection(), any());
    }

    @Test
    void projectsWithoutDonorsStillReturnTheirMetrics() {
        ProjectSnapshotDto project = snapshot();
        project.setDonorId(null);
        when(projects.findByIdAndDeletedFalse(7)).thenReturn(Optional.of(project));
        when(donors.findNamesById(any())).thenReturn(Map.of());
        assertThat(reads.getProject(7).getDonorName()).isNull();
        assertThat(reads.getProject(7).getAwardedTotal()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    private ProjectSnapshotDto snapshot() {
        return ProjectSnapshotDto.builder().id(7).pillarId(3).name("Youth").notes("notes").donorId(8).status("ACTIVE").build();
    }
}

package com.egroup.creawmerl.reporting;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.reporting.dto.*;
import com.egroup.creawmerl.reporting.mapper.NarrativeReportMapper;
import com.egroup.creawmerl.reporting.model.NarrativeReport;
import com.egroup.creawmerl.reporting.repository.NarrativeReportRepository;
import com.egroup.creawmerl.reporting.service.report.NarrativeReportUpdateService;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.reporting.service.access.ReportAccess;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.shared.security.PermissionCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NarrativeReportServiceTest {
    private final NarrativeReportRepository repository = mock(NarrativeReportRepository.class);
    private final ProjectService projects = mock(ProjectService.class);
    private final PillarService pillars = mock(PillarService.class);
    private final PermissionEvaluator permissions = mock(PermissionEvaluator.class);
    private final NarrativeReportUpdateService updates = new NarrativeReportUpdateService(
            repository, projects, pillars, new NarrativeReportMapper(), new ReportAccess(permissions));

    @BeforeEach
    void setUp() {
        var project = ProjectSnapshotDto.builder().id(1).pillarId(3).status("ACTIVE").build();
        when(projects.getActiveProject(1)).thenReturn(project);
        when(projects.getProject(1)).thenReturn(project);
        when(pillars.isActive(3)).thenReturn(true);
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> {
            NarrativeReport row = invocation.getArgument(0); row.setId(8); return row;
        });
    }

    @Test
    void writingAReportNeedsTheProjectsPillar() {
        doThrow(new com.egroup.creawmerl.shared.exception.NotFoundException("Not found.")).when(permissions).require(PermissionCode.REPORT_WRITE, 3);

        assertThatThrownBy(() -> updates.createNarrativeReport(request())).isInstanceOf(com.egroup.creawmerl.shared.exception.NotFoundException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createsAndSubmitsNarrativeReportsUsingTheProjectPillar() {
        var created = updates.createNarrativeReport(request());
        assertThat(created.getNotes()).isEqualTo("Quarterly story");
        assertThat(created.getReportStatus()).isEqualTo("pending");
        NarrativeReport report = new NarrativeReport();
        report.setId(8); report.setProjectId(1);
        when(repository.findByIdAndDeletedFalse(8)).thenReturn(Optional.of(report));
        var submitted = updates.submitNarrativeReport(8, new SubmitNarrativeReportDto(LocalDate.of(2026, 10, 20), "submitted"));
        assertThat(submitted.getReportStatus()).isEqualTo("submitted");
        assertThat(submitted.getSubmittedDate()).isEqualTo(LocalDate.of(2026, 10, 20));
        assertThatThrownBy(() -> updates.submitNarrativeReport(8,
                new SubmitNarrativeReportDto(LocalDate.of(2026, 10, 21), "submitted"))).isInstanceOf(ValidationException.class);
    }

    @Test
    void rejectsInactivePillarsAndReversedReportingPeriods() {
        when(pillars.isActive(3)).thenReturn(false);
        assertThatThrownBy(() -> updates.createNarrativeReport(request())).isInstanceOf(ValidationException.class);
        when(pillars.isActive(3)).thenReturn(true);
        var request = request();
        request.setReportingPeriodStart(LocalDate.of(2026, 10, 1));
        assertThatThrownBy(() -> updates.createNarrativeReport(request)).isInstanceOf(ValidationException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    private CreateNarrativeReportDto request() {
        return new CreateNarrativeReportDto(1, "  Quarterly story  ",
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 9, 30), "pending");
    }
}

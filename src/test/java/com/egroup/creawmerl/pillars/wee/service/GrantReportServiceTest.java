package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.pillars.wee.model.*;
import com.egroup.creawmerl.pillars.wee.repository.*;
import com.egroup.creawmerl.pillars.wee.dto.*;
import com.egroup.creawmerl.pillars.wee.mapper.GrantReportMapper;
import com.egroup.creawmerl.pillars.wee.model.GrantReport;
import com.egroup.creawmerl.pillars.wee.repository.*;
import com.egroup.creawmerl.pillars.wee.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GrantReportServiceTest {
    private final GrantReportRepository reports = mock(GrantReportRepository.class);
    private final WeeGrantApplicationRepository applications = mock(WeeGrantApplicationRepository.class);
    private final WeeGrantAwardRepository awards = mock(WeeGrantAwardRepository.class);
    private final ProjectService projects = mock(ProjectService.class);
    private final DocumentQueryService documents = mock(DocumentQueryService.class);
    private final PermissionEvaluator permissions = mock(PermissionEvaluator.class);
    private final GrantReportMapper mapper = new GrantReportMapper();
    private final GrantReportUpdateService updates = new GrantReportUpdateService(reports, awards, applications,
            projects, documents, mapper, permissions);

    @BeforeEach
    void setUp() {
        WeeGrantAward award = new WeeGrantAward();
        award.setId(2); award.setApplicationId(3);
        WeeGrantApplication application = new WeeGrantApplication();
        application.setId(3); application.setProjectId(4); application.setStatus("APPROVED");
        when(awards.findByIdAndDeletedFalse(2)).thenReturn(Optional.of(award));
        when(applications.findByIdAndDeletedFalse(3)).thenReturn(Optional.of(application));
        when(projects.getProject(4)).thenReturn(ProjectSnapshotDto.builder().id(4).pillarId(5).build());
        when(reports.saveAndFlush(any())).thenAnswer(invocation -> {
            GrantReport report = invocation.getArgument(0); report.setId(6); return report;
        });
    }

    @Test
    void createsAndListsGrantReport() {
        var report = updates.createGrantReport(valid());
        assertThat(report.getId()).isEqualTo(6);
        assertThat(report.getGrantAwardId()).isEqualTo(2);
        GrantReportQueryService queries = new GrantReportQueryService(reports, mapper);
        assertThat(queries.listCalendarSnapshots(List.of())).isEmpty();
        verify(reports, never()).findCalendarSnapshotsForProjects(anyList());
        queries.listCalendarSnapshots(List.of(4));
        verify(reports).findCalendarSnapshotsForProjects(List.of(4));
    }

    @Test
    void rejectsInvalidReportWrites() {
        assertThatThrownBy(() -> updates.createGrantReport(new CreateGrantReportDto(2,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 31))))
                .isInstanceOf(ValidationException.class);
        WeeGrantApplication unapproved = new WeeGrantApplication(); unapproved.setStatus("ACTIVE");
        when(applications.findByIdAndDeletedFalse(3)).thenReturn(Optional.of(unapproved));
        assertThatThrownBy(() -> updates.createGrantReport(valid())).isInstanceOf(ValidationException.class);
        verify(reports, never()).saveAndFlush(any());
    }

    @Test
    void submitsWithOwnedDocument() {
        when(reports.findByIdAndDeletedFalse(6)).thenReturn(Optional.of(report()));
        var submitted = updates.submitGrantReport(6, new SubmitGrantReportDto(LocalDate.of(2026, 10, 20), 8));
        assertThat(submitted.getDocumentId()).isEqualTo(8);
        assertThat(submitted.getSubmittedDate()).isEqualTo(LocalDate.of(2026, 10, 20));
        verify(documents).requireUploadedDocument(8, DocumentOwnerType.GRANT_REPORT, 6);
    }

    @Test
    void rejectsDocumentForDifferentOwner() {
        when(reports.findByIdAndDeletedFalse(6)).thenReturn(Optional.of(report()));
        doThrow(ValidationException.field("documentId", "Wrong owner")).when(documents)
                .requireUploadedDocument(8, DocumentOwnerType.GRANT_REPORT, 6);
        assertThatThrownBy(() -> updates.submitGrantReport(6, new SubmitGrantReportDto(LocalDate.of(2026, 10, 20), 8)))
                .isInstanceOf(ValidationException.class);
        verify(reports, never()).saveAndFlush(any());
    }

    @Test
    void aggregatesProjectMetrics() {
        ProjectGrantMetricsRepository repository = mock(ProjectGrantMetricsRepository.class);
        var service = new ProjectGrantMetricsService(repository, applications);
        LocalDate asOf = LocalDate.of(2026, 11, 1);
        when(repository.findForProjects(List.of(4, 9), asOf)).thenReturn(List.of(
                ProjectGrantMetricsDto.builder()
                        .projectId(4)
                        .applicationsCount(1)
                        .awardsCount(1)
                        .awardedTotal(new BigDecimal("1000.00"))
                        .disbursedTotal(new BigDecimal("400.00"))
                        .overdueReportsCount(1)
                        .build()));
        var result = service.findForProjects(List.of(4, 9), asOf);
        assertThat(result.get(4).getAwardedTotal()).isEqualByComparingTo("1000.00");
        assertThat(result.get(4).getDisbursedTotal()).isEqualByComparingTo("400.00");
        assertThat(result.get(4).getOverdueReportsCount()).isEqualTo(1);
        assertThat(result.get(9).getApplicationsCount()).isZero();
        assertThat(service.findForProjects(List.of(), asOf)).isEmpty();
    }

    private CreateGrantReportDto valid() {
        return new CreateGrantReportDto(2, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 31));
    }

    private GrantReport report() {
        GrantReport report = new GrantReport(); report.setId(6); report.setGrantAwardId(2); return report;
    }
}

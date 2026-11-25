package com.egroup.creawmerl.reporting.service.report;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.reporting.dto.CreateNarrativeReportDto;
import com.egroup.creawmerl.reporting.dto.NarrativeReportResponseDto;
import com.egroup.creawmerl.reporting.dto.SubmitNarrativeReportDto;
import com.egroup.creawmerl.reporting.mapper.NarrativeReportMapper;
import com.egroup.creawmerl.reporting.model.NarrativeReport;
import com.egroup.creawmerl.reporting.repository.NarrativeReportRepository;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.TextUtils;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.reporting.model.ReportStatus;
import com.egroup.creawmerl.reporting.service.access.ReportAccess;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class NarrativeReportUpdateService {

    private final NarrativeReportRepository narrativeReportRepository;
    private final ProjectService projectQueryService;
    private final PillarService pillarService;
    private final NarrativeReportMapper narrativeReportMapper;
    private final ReportAccess access;

    @Auditable
    public NarrativeReportResponseDto createNarrativeReport(final CreateNarrativeReportDto request) {
        ProjectSnapshotDto project = projectQueryService.getActiveProject(request.getProjectId());
        access.require(PermissionCode.REPORT_WRITE, project.getPillarId());
        if (!pillarService.isActive(project.getPillarId())) {
            throw ValidationException.field("projectId", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        if (request.getReportingPeriodStart().isAfter(request.getReportingPeriodEnd())) {
            throw ValidationException.field("reportingPeriodEnd", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        NarrativeReport report = new NarrativeReport();
        report.setProjectId(project.getId());
        report.setNotes(TextUtils.trimToNull(request.getNotes()));
        report.setReportingPeriodStart(request.getReportingPeriodStart());
        report.setReportingPeriodEnd(request.getReportingPeriodEnd());
        report.setReportStatus(ReportStatus.PENDING.value());
        narrativeReportRepository.saveAndFlush(report);
        log.info("[REPORT][Create] narrative report created: reportId={}, projectId={}", report.getId(), project.getId());
        return narrativeReportMapper.toDto(report);
    }

    @Auditable(payloadIndex = 1)
    public NarrativeReportResponseDto submitNarrativeReport(final Integer id, final SubmitNarrativeReportDto request) {
        NarrativeReport report = narrativeReportRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        ProjectSnapshotDto project = projectQueryService.getProject(report.getProjectId());
        access.require(PermissionCode.REPORT_UPDATE, project.getPillarId());
        if (!ReportStatus.PENDING.value().equals(report.getReportStatus())) {
            throw ValidationException.field("reportStatus", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        report.setSubmittedDate(request.getSubmittedDate());
        report.setReportStatus(ReportStatus.SUBMITTED.value());
        narrativeReportRepository.saveAndFlush(report);
        log.info("[REPORT][Submit] narrative report submitted: reportId={}, projectId={}", id, report.getProjectId());
        return narrativeReportMapper.toDto(report);
    }
}

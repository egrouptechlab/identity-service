package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.wee.dto.CreateGrantReportDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantReportResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.SubmitGrantReportDto;
import com.egroup.creawmerl.pillars.wee.mapper.GrantReportMapper;
import com.egroup.creawmerl.pillars.wee.model.GrantReport;
import com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantApplication;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantAward;
import com.egroup.creawmerl.pillars.wee.repository.GrantReportRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantApplicationRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantAwardRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class GrantReportUpdateService {


    private final GrantReportRepository grantReportRepository;
    private final WeeGrantAwardRepository awardRepository;
    private final WeeGrantApplicationRepository applicationRepository;
    private final ProjectService projectQueryService;
    private final DocumentQueryService documentQueryService;
    private final GrantReportMapper grantReportMapper;
    private final PermissionEvaluator permissionEvaluator;

    @Auditable
    public GrantReportResponseDto createGrantReport(final CreateGrantReportDto request) {
        WeeGrantAward award = findAward(request.getGrantAwardId());
        WeeGrantApplication application = findApplication(award.getApplicationId());
        if (!GrantApplicationStatus.APPROVED.name().equals(application.getStatus())) {
            throw ValidationException.field("grantAwardId", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        ProjectSnapshotDto project = projectQueryService.getProject(application.getProjectId());
        if (request.getReportingPeriodStart() == null || request.getReportingPeriodEnd() == null || request.getDueDate() == null
                || request.getReportingPeriodStart().isAfter(request.getReportingPeriodEnd())
                || request.getReportingPeriodEnd().isAfter(request.getDueDate())) {
            throw ValidationException.field("reportingPeriodStart", UserMessages.NOT_AN_ALLOWED_VALUE);
        }

        GrantReport report = new GrantReport();
        report.setGrantAwardId(award.getId());
        report.setReportingPeriodStart(request.getReportingPeriodStart());
        report.setReportingPeriodEnd(request.getReportingPeriodEnd());
        report.setDueDate(request.getDueDate());
        grantReportRepository.saveAndFlush(report);
        log.info("[WEE][GrantReport] grant report scheduled: grantReportId={}, awardId={}, dueDate={}", report.getId(), award.getId(), report.getDueDate());
        return grantReportMapper.toDto(report);
    }

    @Auditable(payloadIndex = 1)
    public GrantReportResponseDto submitGrantReport(final Integer id, final SubmitGrantReportDto request) {
        GrantReport report = grantReportRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        WeeGrantAward award = findAward(report.getGrantAwardId());
        WeeGrantApplication application = findApplication(award.getApplicationId());
        ProjectSnapshotDto project = projectQueryService.getProject(application.getProjectId());
        permissionEvaluator.require(PermissionCode.REPORT_UPDATE, project.getPillarId());
        if (request.getSubmittedDate() == null || request.getDocumentId() == null) {
            throw ValidationException.field("documentId", UserMessages.VALUE_REQUIRED);
        }
        documentQueryService.requireUploadedDocument(request.getDocumentId(), DocumentOwnerType.GRANT_REPORT, report.getId());
        report.setSubmittedDate(request.getSubmittedDate());
        report.setDocumentId(request.getDocumentId());
        log.info("[WEE][GrantReport] grant report submitted: grantReportId={}, awardId={}, documentId={}", id, award.getId(), request.getDocumentId());
        return grantReportMapper.toDto(grantReportRepository.saveAndFlush(report));
    }

    private WeeGrantAward findAward(final Integer awardId) {
        return awardRepository.findByIdAndDeletedFalse(awardId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }


    private WeeGrantApplication findApplication(final Integer applicationId) {
        return applicationRepository.findByIdAndDeletedFalse(applicationId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }
}

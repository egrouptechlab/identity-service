package com.egroup.creawmerl.reporting.service.report;

import com.egroup.creawmerl.platform.documents.dto.CreatePortalDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.ReportDocumentCaptureService;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.reporting.model.NarrativeReport;
import com.egroup.creawmerl.reporting.repository.NarrativeReportRepository;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.wee.dto.GrantReportSnapshotDto;
import com.egroup.creawmerl.pillars.wee.service.GrantReportQueryService;
import com.egroup.creawmerl.reporting.service.access.ReportAccess;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.egroup.creawmerl.reporting.dto.ReportDocumentResponseDto;
import com.egroup.creawmerl.reporting.mapper.ReportDocumentMapper;

/** Resolves a report's pillar, checks the caller's {@code REPORT_*} code for it, then delegates to the documents module. */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ReportDocumentService {

    private static final String REPORT_DOCUMENT_TYPE = "report";

    private final ReportDocumentCaptureService documentUpdateService;
    private final DocumentQueryService documentQueryService;
    private final NarrativeReportRepository narrativeReportRepository;
    private final ProjectService projectQueryService;
    private final GrantReportQueryService grantReportQueryService;
    private final ReportDocumentMapper documentMapper;
    private final ReportAccess access;

    public ReportDocumentResponseDto createReportDocument(final CreatePortalDocumentRequestDto request) {
        if (!REPORT_DOCUMENT_TYPE.equalsIgnoreCase(request.getDocumentType())) {
            throw ValidationException.field("documentType", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        Integer pillarId = findPillar(request.getOwnerType(), request.getOwnerId());
        access.require(PermissionCode.REPORT_WRITE, pillarId);
        return documentMapper.toDto(documentUpdateService.createPortalDocument(request, pillarId));
    }

    public ReportDocumentResponseDto downloadReportDocument(final Integer documentId) {
        DocumentResponseDto document = documentQueryService.findDocument(documentId);
        if (document.getOwnerType() != DocumentOwnerType.NARRATIVE_REPORT
                && document.getOwnerType() != DocumentOwnerType.GRANT_REPORT) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
        Integer pillarId = findPillar(document.getOwnerType().name().toLowerCase(java.util.Locale.ROOT), document.getOwnerId());
        access.require(PermissionCode.REPORT_READ, pillarId);
        log.info("[REPORT][Download] report document download: documentId={}, ownerType={}, ownerId={}", documentId, document.getOwnerType(), document.getOwnerId());
        return documentMapper.toDto(documentQueryService.downloadReportDocument(documentId, pillarId));
    }

    private Integer findPillar(final String ownerType, final Integer ownerId) {
        if ("narrative_report".equals(ownerType)) {
            NarrativeReport report = narrativeReportRepository.findByIdAndDeletedFalse(ownerId)
                    .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
            return projectQueryService.getProject(report.getProjectId()).getPillarId();
        }
        if ("grant_report".equals(ownerType)) {
            GrantReportSnapshotDto report = grantReportQueryService.getCalendarSnapshot(ownerId);
            return projectQueryService.getProject(report.getProjectId()).getPillarId();
        }
        throw ValidationException.field("ownerType", UserMessages.NOT_AN_ALLOWED_VALUE);
    }
}

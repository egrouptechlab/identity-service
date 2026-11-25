package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.documents.dto.AddDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentReviewRequestDto;
import com.egroup.creawmerl.platform.documents.dto.PortalDocumentResponseDto;
import com.egroup.creawmerl.platform.documents.mapper.PortalDocumentMapper;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.documents.service.DocumentReviewService;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * Attaching, fetching and reviewing files on VAWG legal cases and mediation cases, delegating to
 * the documents module. A case is always VAWG, so the route's fixed-pillar gate is enough; this
 * only needs the active pillar id to pass through, plus the cross-owner and maker-≠-checker checks
 * a case id in the path doesn't get from the documents module itself.
 */
@Service
@RequiredArgsConstructor
public class CaseDocumentService {

    private final LegalQueryService legalQueryService;
    private final MediationQueryService mediationQueryService;
    private final VawgAccess access;
    private final LiveEnrollmentService liveEnrollments;
    private final DocumentCaptureService documentCaptureService;
    private final DocumentQueryService documentQueryService;
    private final DocumentReviewService documentReviewService;
    private final PortalDocumentMapper documentMapper;

    @Auditable(payloadIndex = 1)
    @Transactional
    public PortalDocumentResponseDto addLegalCaseDocument(final int caseId, final AddDocumentRequestDto dto) {
        int pillarId = access.requireActivePillar();
        LegalCase legalCase = legalQueryService.findCase(caseId);
        DocumentOwnerDto owner = new DocumentOwnerDto(DocumentOwnerType.LEGAL_CASE, legalCase.getId(), participantOf(legalCase.getEnrollmentId()));
        return documentMapper.toDto(documentCaptureService.addDocument(owner, pillarId, dto.documentType(), dto.fileUrl()));
    }

    @Transactional
    public PortalDocumentResponseDto downloadLegalCaseDocument(final int caseId, final int documentId) {
        int pillarId = access.requireActivePillar();
        requireOwnedDocument(documentId, DocumentOwnerType.LEGAL_CASE, caseId);
        return documentMapper.toDto(documentQueryService.downloadDocument(documentId, pillarId));
    }

    @Transactional
    public PortalDocumentResponseDto reviewLegalCaseDocument(final int caseId, final int documentId, final DocumentReviewRequestDto dto) {
        int pillarId = access.requireActivePillar();
        requireReviewable(documentId, DocumentOwnerType.LEGAL_CASE, caseId);
        return documentMapper.toDto(documentReviewService.reviewDocument(documentId, pillarId, dto));
    }

    @Auditable(payloadIndex = 1)
    @Transactional
    public PortalDocumentResponseDto addMediationCaseDocument(final int caseId, final AddDocumentRequestDto dto) {
        int pillarId = access.requireActivePillar();
        MediationCase mediationCase = mediationQueryService.findCase(caseId);
        DocumentOwnerDto owner = new DocumentOwnerDto(DocumentOwnerType.MEDIATION_CASE, mediationCase.getId(),
                participantOf(mediationCase.getEnrollmentId()));
        return documentMapper.toDto(documentCaptureService.addDocument(owner, pillarId, dto.documentType(), dto.fileUrl()));
    }

    @Transactional
    public PortalDocumentResponseDto downloadMediationCaseDocument(final int caseId, final int documentId) {
        int pillarId = access.requireActivePillar();
        requireOwnedDocument(documentId, DocumentOwnerType.MEDIATION_CASE, caseId);
        return documentMapper.toDto(documentQueryService.downloadDocument(documentId, pillarId));
    }

    @Transactional
    public PortalDocumentResponseDto reviewMediationCaseDocument(final int caseId, final int documentId, final DocumentReviewRequestDto dto) {
        int pillarId = access.requireActivePillar();
        requireReviewable(documentId, DocumentOwnerType.MEDIATION_CASE, caseId);
        return documentMapper.toDto(documentReviewService.reviewDocument(documentId, pillarId, dto));
    }

    private Integer participantOf(final Integer enrollmentId) {
        return liveEnrollments.findParticipantIds(List.of(enrollmentId)).get(enrollmentId);
    }

    /** The document, when it's really this case's; 404 otherwise, so a caller can't probe another case's files. */
    private DocumentResponseDto requireOwnedDocument(final int documentId, final DocumentOwnerType ownerType, final int ownerId) {
        DocumentResponseDto document = documentQueryService.findDocument(documentId);
        if (document.getOwnerType() != ownerType || !document.getOwnerId().equals(ownerId)) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
        return document;
    }

    /** As {@link #requireOwnedDocument}, plus 403 when the reviewer is whoever captured it. */
    private DocumentResponseDto requireReviewable(final int documentId, final DocumentOwnerType ownerType, final int ownerId) {
        DocumentResponseDto document = requireOwnedDocument(documentId, ownerType, ownerId);
        if (Objects.equals(document.getCapturedBy(), CurrentUser.requireId())) {
            throw new ForbiddenException("You can't review a document you uploaded.");
        }
        return document;
    }
}

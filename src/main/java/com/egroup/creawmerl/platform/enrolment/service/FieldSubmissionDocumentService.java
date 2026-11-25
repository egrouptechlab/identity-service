package com.egroup.creawmerl.platform.enrolment.service;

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
import com.egroup.creawmerl.platform.enrolment.model.ParticipantStageEvent;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * Attaching, fetching and reviewing files on a field-submission stage event ({@code /field-submissions}).
 * Unlike the VAWG case routes, this spans any pillar, so each action narrows to the submission's own
 * pillar itself (404 outside it, 403 held nowhere) rather than relying on a fixed-pillar route.
 */
@Service
@RequiredArgsConstructor
public class FieldSubmissionDocumentService {

    private final FieldSubmissionQueryService queryService;
    private final EnrollmentAccess access;
    private final DocumentCaptureService documentCaptureService;
    private final DocumentQueryService documentQueryService;
    private final DocumentReviewService documentReviewService;
    private final PortalDocumentMapper documentMapper;

    @Auditable(payloadIndex = 1)
    @Transactional
    public PortalDocumentResponseDto addDocument(final int eventId, final AddDocumentRequestDto dto) {
        ParticipantStageEvent event = queryService.findFieldSubmission(eventId);
        int pillarId = queryService.findEnrollment(event).getPillarId();
        access.require(PermissionCode.PARTICIPANT_WRITE, pillarId);
        DocumentOwnerDto owner = new DocumentOwnerDto(DocumentOwnerType.PARTICIPANT_STAGE_EVENT, event.getId(),
                queryService.findEnrollment(event).getParticipantId());
        return documentMapper.toDto(documentCaptureService.addDocument(owner, pillarId, dto.documentType(), dto.fileUrl()));
    }

    @Transactional
    public PortalDocumentResponseDto downloadDocument(final int eventId, final int documentId) {
        ParticipantStageEvent event = queryService.findFieldSubmission(eventId);
        int pillarId = queryService.findEnrollment(event).getPillarId();
        access.require(PermissionCode.PARTICIPANT_READ, pillarId);
        requireOwnedDocument(documentId, event.getId());
        return documentMapper.toDto(documentQueryService.downloadDocument(documentId, pillarId));
    }

    @Transactional
    public PortalDocumentResponseDto reviewDocument(final int eventId, final int documentId, final DocumentReviewRequestDto dto) {
        ParticipantStageEvent event = queryService.findFieldSubmission(eventId);
        int pillarId = queryService.findEnrollment(event).getPillarId();
        access.require(PermissionCode.DOCUMENT_VERIFY, pillarId);
        DocumentResponseDto document = requireOwnedDocument(documentId, event.getId());
        if (Objects.equals(document.getCapturedBy(), CurrentUser.requireId())) {
            throw new ForbiddenException("You can't review a document you uploaded.");
        }
        return documentMapper.toDto(documentReviewService.reviewDocument(documentId, pillarId, dto));
    }

    /** The document, when it's really this submission's; 404 otherwise, so a caller can't probe another submission's files. */
    private DocumentResponseDto requireOwnedDocument(final int documentId, final int eventId) {
        DocumentResponseDto document = documentQueryService.findDocument(documentId);
        if (document.getOwnerType() != DocumentOwnerType.PARTICIPANT_STAGE_EVENT || !document.getOwnerId().equals(eventId)) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
        return document;
    }
}

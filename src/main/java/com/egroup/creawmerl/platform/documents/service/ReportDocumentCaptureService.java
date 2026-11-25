package com.egroup.creawmerl.platform.documents.service;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.documents.dto.CreatePortalDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.mapper.DocumentMapper;
import com.egroup.creawmerl.platform.documents.model.Document;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.model.VerificationStatus;
import com.egroup.creawmerl.platform.documents.repository.DocumentRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportDocumentCaptureService {

    private final DocumentRepository documentRepository;
    private final DocumentMapper documentMapper;

    @Auditable
    @Transactional
    public DocumentResponseDto createPortalDocument(final CreatePortalDocumentRequestDto request, final Integer pillarId) {
        DocumentOwnerType ownerType;
        try {
            ownerType = DocumentOwnerType.valueOf(request.getOwnerType().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw ValidationException.field("ownerType", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        if (ownerType != DocumentOwnerType.NARRATIVE_REPORT && ownerType != DocumentOwnerType.GRANT_REPORT) {
            throw ValidationException.field("ownerType", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        if (!"report".equalsIgnoreCase(request.getDocumentType())) {
            throw ValidationException.field("documentType", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        Document document = new Document();
        document.setOwnerType(ownerType);
        document.setOwnerId(request.getOwnerId());
        document.setParticipantId(request.getParticipantId());
        document.setDocumentType("REPORT");
        document.setFileUrl(request.getFileUrl().trim());
        document.setPageCount(request.getPageCount());
        document.setCapturedBy(CurrentUser.requireId());
        document.setVerificationStatus(VerificationStatus.UPLOADED);
        documentRepository.saveAndFlush(document);
        log.info("[DOCUMENT][Report] report document added: documentId={}, ownerType={}, ownerId={}, pillarId={}", document.getId(), ownerType, request.getOwnerId(), pillarId);
        return documentMapper.toDto(document);
    }
}

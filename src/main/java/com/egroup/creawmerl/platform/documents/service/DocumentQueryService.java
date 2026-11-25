package com.egroup.creawmerl.platform.documents.service;

import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.dto.RequiredDocumentResponseDto;
import com.egroup.creawmerl.platform.documents.mapper.DocumentMapper;
import com.egroup.creawmerl.platform.documents.model.Document;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.model.DocumentRequirement;
import com.egroup.creawmerl.platform.documents.model.RequiredDocumentStatus;
import com.egroup.creawmerl.platform.documents.model.VerificationStatus;
import com.egroup.creawmerl.platform.documents.repository.DocumentRepository;
import com.egroup.creawmerl.platform.documents.repository.DocumentRequirementRepository;
import com.egroup.creawmerl.platform.audit.write.AuditAction;
import com.egroup.creawmerl.platform.audit.write.AuditWriter;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reading document metadata for the record modules. Lists never carry {@code file_url}; only a
 * download does, and each download writes one {@code DOWNLOAD} audit row, so no survivor's file is
 * opened without a trace.
 */
@Service
@RequiredArgsConstructor
public class DocumentQueryService {

    /** The requirements of the enrolment screen (mobile contract, Enrolments). */
    private static final String ENROLMENT_FORM = "ENROLMENT";

    private final DocumentRepository documentRepository;
    private final DocumentRequirementRepository requirementRepository;
    private final AuditWriter auditWriter;
    private final DocumentMapper documentMapper;

    /** A record's documents, without their files. */
    @Transactional(readOnly = true)
    public List<DocumentResponseDto> listDocuments(final DocumentOwnerDto owner, final Integer pillarId) {
        return documentRepository.findByOwnerTypeAndOwnerIdAndDeletedFalseOrderById(owner.ownerType(), owner.ownerId()).stream()
                .map(documentMapper::toDto).toList();
    }

    /**
     * The documents of several records of one type, without their files, by record id, in one query. A record
     * with no documents is absent from the map.
     */
    @Transactional(readOnly = true)
    public Map<Integer, List<DocumentResponseDto>> listDocumentsByOwner(final DocumentOwnerType ownerType, final Collection<Integer> ownerIds) {
        if (ownerIds.isEmpty()) return Map.of();
        return documentRepository.findByOwnerTypeAndOwnerIdInAndDeletedFalseOrderById(ownerType, ownerIds).stream()
                .collect(Collectors.groupingBy(Document::getOwnerId, Collectors.mapping(documentMapper::toDto, Collectors.toList())));
    }

    /** A document's row, without its file, so the owning module can find the record and its pillar before a download. */
    @Transactional(readOnly = true)
    public DocumentResponseDto findDocument(final int documentId) {
        return documentMapper.toDto(loadDocument(documentId));
    }

    /**
     * The document with its {@code file_url}. Writes one {@code DOWNLOAD} audit row. A document
     * whose file isn't uploaded yet → 422.
     */
    @Transactional
    public DocumentResponseDto downloadDocument(final int documentId, final Integer pillarId) {
        Document document = loadDocument(documentId);
        if (document.getFileUrl() == null) {
            throw ValidationException.field("document_id", "This document hasn't been uploaded yet.");
        }
        auditWriter.recordChange(Document.TABLE, document.getId(), AuditAction.DOWNLOAD, null, null);
        return documentMapper.toDownloadDto(document);
    }

    @Transactional
    public DocumentResponseDto downloadReportDocument(final int documentId, final Integer pillarId) {
        Document document = loadDocument(documentId);
        if (document.getOwnerType() != DocumentOwnerType.NARRATIVE_REPORT
                && document.getOwnerType() != DocumentOwnerType.GRANT_REPORT) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
        if (document.getFileUrl() == null || document.getFileUrl().isBlank()) {
            throw ValidationException.field("documentId", "This document hasn't been uploaded yet.");
        }
        auditWriter.recordChange(Document.TABLE, document.getId(), AuditAction.DOWNLOAD, null, null);
        return documentMapper.toDownloadDto(document);
    }

    @Transactional(readOnly = true)
    public void requireUploadedDocument(final Integer id, final DocumentOwnerType ownerType, final Integer ownerId) {
        Document document = loadDocument(id);
        if (document.getOwnerType() != ownerType || !document.getOwnerId().equals(ownerId)) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
        if (document.getFileUrl() == null || document.getFileUrl().isBlank()
                || (document.getVerificationStatus() != VerificationStatus.UPLOADED
                    && document.getVerificationStatus() != VerificationStatus.VERIFIED)) {
            throw ValidationException.field("documentId", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
    }

    /**
     * The required documents of a pillar's enrolment (the {@code ENROLMENT} requirements and the
     * pillar's forms) and where the participant stands on each: {@code VERIFIED}, {@code UPLOADED},
     * or {@code MISSING} when there is none, it isn't uploaded yet, or it was rejected.
     */
    @Transactional(readOnly = true)
    public List<RequiredDocumentResponseDto> listRequiredDocumentStatus(final int pillarId, final int participantId) {
        Map<String, Set<VerificationStatus>> statusesByType = documentRepository.findByParticipantIdAndDeletedFalse(participantId).stream()
                .collect(Collectors.groupingBy(Document::getDocumentType, Collectors.mapping(Document::getVerificationStatus, Collectors.toSet())));
        return requirementRepository.findActive().stream()
                .filter(DocumentRequirement::isRequired)
                .filter(requirement -> isForEnrolment(requirement, pillarId))
                .map(DocumentRequirement::getDocumentType)
                .distinct()
                .map(type -> documentMapper.toRequiredDto(type, toRequiredStatus(statusesByType.getOrDefault(type, Set.of()))))
                .toList();
    }

    /** Whether the requirement belongs to the pillar's enrolment: one of the pillar's forms, or the shared enrolment screen. */
    private static boolean isForEnrolment(final DocumentRequirement requirement, final int pillarId) {
        if (requirement.getPillarId() != null) {
            return requirement.getPillarId() == pillarId;
        }
        return ENROLMENT_FORM.equals(requirement.getFormCode());
    }

    private static RequiredDocumentStatus toRequiredStatus(final Set<VerificationStatus> statuses) {
        if (statuses.contains(VerificationStatus.VERIFIED)) return RequiredDocumentStatus.VERIFIED;
        if (statuses.contains(VerificationStatus.UPLOADED)) return RequiredDocumentStatus.UPLOADED;
        return RequiredDocumentStatus.MISSING;
    }

    private Document loadDocument(final int documentId) {
        return documentRepository.findById(documentId).filter(document -> !document.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }
}

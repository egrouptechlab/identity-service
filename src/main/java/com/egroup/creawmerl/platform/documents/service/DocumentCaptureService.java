package com.egroup.creawmerl.platform.documents.service;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.dto.FieldDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.mapper.DocumentMapper;
import com.egroup.creawmerl.platform.documents.model.Document;
import com.egroup.creawmerl.platform.documents.model.DocumentRequirement;
import com.egroup.creawmerl.platform.documents.model.VerificationStatus;
import com.egroup.creawmerl.platform.documents.repository.DocumentRepository;
import com.egroup.creawmerl.platform.documents.repository.DocumentRequirementRepository;
import com.egroup.creawmerl.shared.dto.FieldErrorDto;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Creating document metadata for every record module, from both channels (mobile contract,
 * Documents; the portal's document calls). A document has no pillar of its own, so the owning
 * module, which knows the record, passes the pillar the permission checks use.
 *
 * <ul>
 *     <li>The clients upload files themselves; the backend only stores each file's URL, never its bytes.</li>
 *     <li>Field captures are checked against the form's {@code document_requirement} rows and saved
 *     as {@code UPLOADED} with their {@code fileUrl}, or as {@code PENDING_UPLOAD} when deferred to the portal.</li>
 *     <li>Document types are UPPER_SNAKE codes, stored as sent, as the requirements are.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentCaptureService {

    private final DocumentRepository documentRepository;
    private final DocumentRequirementRepository requirementRepository;
    private final DocumentMapper documentMapper;

    /**
     * Saves a field create's {@code documents}: only types the form lists, every required type
     * present, and a deferral only where the requirement allows it. Nothing is saved on a 422. Runs
     * in the owner's transaction, so the documents commit with their record.
     */
    @Transactional
    public List<DocumentResponseDto> attachFieldDocuments(final DocumentOwnerDto owner, final String formCode, final Integer pillarId,
                                                          final List<FieldDocumentRequestDto> entries) {
        return attachFieldDocuments(owner, formCode, pillarId, entries, true);
    }

    /**
     * As {@link #attachFieldDocuments(DocumentOwnerDto, String, Integer, List)}, except that the form's required
     * types are required only when {@code requiredTypesApply}: some forms need them only for some records (the
     * P3 and PRC forms only for the case types that need them).
     */
    @Transactional
    public List<DocumentResponseDto> attachFieldDocuments(final DocumentOwnerDto owner, final String formCode, final Integer pillarId,
                                                          final List<FieldDocumentRequestDto> entries, final boolean requiredTypesApply) {
        Map<String, DocumentRequirement> requirements = listFormRequirements(formCode, pillarId).stream()
                .collect(Collectors.toMap(DocumentRequirement::getDocumentType, Function.identity()));
        requireListedTypes(entries, requirements);
        if (requiredTypesApply) requireRequiredTypes(entries, requirements.values());
        requireFileUrls(entries);

        int capturedBy = CurrentUser.requireId();
        List<Document> documents = new ArrayList<>();
        for (FieldDocumentRequestDto entry : entries) {
            documents.add(newCapturedDocument(owner, entry, capturedBy));
        }
        log.info("[DOCUMENT][Capture] field documents captured: ownerType={}, ownerId={}, formCode={}, count={}", owner.ownerType(), owner.ownerId(), formCode, documents.size());
        return documentRepository.saveAll(documents).stream().map(documentMapper::toDto).toList();
    }

    /**
     * Saves a portal upload as {@code UPLOADED}, needing {@code DOCUMENT_UPLOAD} on the record's pillar. 422 when the type
     * isn't an UPPER_SNAKE code or {@code fileUrl} is blank; the requirements aren't checked here.
     */
    @Transactional
    public DocumentResponseDto addDocument(final DocumentOwnerDto owner, final Integer pillarId, final String documentType, final String fileUrl) {
        if (documentType == null || !documentType.matches(ValidationPatterns.UPPER_SNAKE_CODE)) {
            throw ValidationException.field("documentType", "Use a document type code, such as CONSENT_FORM.");
        }
        if (fileUrl == null || fileUrl.isBlank()) throw ValidationException.field("fileUrl", UserMessages.REQUIRED);

        Document document = newDocument(owner, documentType, CurrentUser.requireId());
        document.setFileUrl(fileUrl.trim());
        document.setVerificationStatus(VerificationStatus.UPLOADED);
        documentRepository.saveAndFlush(document);
        log.info("[DOCUMENT][Add] document added: documentId={}, ownerType={}, ownerId={}, documentType={}", document.getId(), document.getOwnerType(), document.getOwnerId(), documentType);
        return documentMapper.toDto(document);
    }

    /** The active requirements of one form: the pillar's own and those shared by every pillar. */
    private List<DocumentRequirement> listFormRequirements(final String formCode, final Integer pillarId) {
        return requirementRepository.findActive().stream()
                .filter(requirement -> requirement.getFormCode().equals(formCode))
                .filter(requirement -> requirement.getPillarId() == null || requirement.getPillarId().equals(pillarId))
                .toList();
    }

    /** 422 naming each entry whose type the form doesn't list, or that is deferred where its requirement doesn't allow it. */
    private static void requireListedTypes(final List<FieldDocumentRequestDto> entries, final Map<String, DocumentRequirement> requirements) {
        List<FieldErrorDto> errors = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            FieldDocumentRequestDto entry = entries.get(i);
            DocumentRequirement requirement = requirements.get(entry.documentType());
            if (requirement == null) {
                errors.add(new FieldErrorDto("documents[%d].documentType".formatted(i), FieldErrorDto.INVALID, "This form doesn't take this document."));
            } else if (entry.isDeferred() && !requirement.isCanDefer()) {
                errors.add(new FieldErrorDto("documents[%d].deferred".formatted(i), FieldErrorDto.INVALID, "This document can't be added later."));
            }
        }
        if (!errors.isEmpty()) throw new ValidationException(UserMessages.INVALID_INPUT, errors);
    }

    /** 422 naming each entry that isn't deferred but has no {@code fileUrl}: the app uploads the file before it sends the record. */
    private static void requireFileUrls(final List<FieldDocumentRequestDto> entries) {
        List<FieldErrorDto> errors = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            FieldDocumentRequestDto entry = entries.get(i);
            if (!entry.isDeferred() && (entry.fileUrl() == null || entry.fileUrl().isBlank())) {
                errors.add(new FieldErrorDto("documents[%d].fileUrl".formatted(i), FieldErrorDto.REQUIRED, "Upload the file, or mark it to add later."));
            }
        }
        if (!errors.isEmpty()) throw new ValidationException(UserMessages.INVALID_INPUT, errors);
    }

    /** 422 naming each required type with no entry. */
    private static void requireRequiredTypes(final List<FieldDocumentRequestDto> entries, final Iterable<DocumentRequirement> requirements) {
        List<String> types = entries.stream().map(FieldDocumentRequestDto::documentType).toList();
        List<FieldErrorDto> errors = new ArrayList<>();
        for (DocumentRequirement requirement : requirements) {
            if (requirement.isRequired() && !types.contains(requirement.getDocumentType())) {
                errors.add(new FieldErrorDto("documents", FieldErrorDto.REQUIRED,
                        "%s is required.".formatted(requirement.getDocumentType())));
            }
        }
        if (!errors.isEmpty()) throw new ValidationException(UserMessages.INVALID_INPUT, errors);
    }

    /** A field capture: {@code UPLOADED} with the file the app uploaded, or {@code PENDING_UPLOAD} when deferred to the portal. */
    private static Document newCapturedDocument(final DocumentOwnerDto owner, final FieldDocumentRequestDto entry, final int capturedBy) {
        Document document = newDocument(owner, entry.documentType(), capturedBy);
        document.setPageCount(entry.pages());
        document.setDeferred(entry.isDeferred());
        if (entry.isDeferred()) {
            document.setVerificationStatus(VerificationStatus.PENDING_UPLOAD);
        } else {
            document.setFileUrl(entry.fileUrl().trim());
            document.setVerificationStatus(VerificationStatus.UPLOADED);
        }
        return document;
    }

    private static Document newDocument(final DocumentOwnerDto owner, final String documentType, final int capturedBy) {
        Document document = new Document();
        document.setOwnerType(owner.ownerType());
        document.setOwnerId(owner.ownerId());
        document.setParticipantId(owner.participantId());
        document.setDocumentType(documentType);
        document.setCapturedBy(capturedBy);
        return document;
    }
}

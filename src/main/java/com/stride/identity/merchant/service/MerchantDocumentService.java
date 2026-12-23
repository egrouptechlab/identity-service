package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.DocumentOwnerType;
import com.stride.identity.platform.reference.DocumentStatus;

import com.stride.identity.merchant.dto.DocumentFileLinkResponse;
import com.stride.identity.merchant.dto.DocumentReviewRequest;
import com.stride.identity.merchant.dto.DocumentUploadRequest;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.mapper.KybDocumentMapper;
import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.merchant.repository.KycDocumentRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditFields;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.DbTime;
import com.stride.identity.shared.validation.ReasonValidator;
import java.time.Clock;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * KYB documents (ONB-04). The portal uploads each file to document storage and registers it here
 * by URL; this service keeps the URL and the review outcome, never the file itself.
 *
 * <p>A document belongs to the merchant ({@code ORGANISATION}) or to one of its linked people
 * ({@code PERSON}). It starts {@code UPLOADED} and is reviewed once, to {@code ACCEPTED} or
 * {@code REJECTED}.</p>
 */
@Service
@RequiredArgsConstructor
public class MerchantDocumentService {

    public static final Set<String> ALLOWED_MIME_TYPES = Set.of("application/pdf", "image/jpeg", "image/png");
    private static final Set<String> REVIEW_DECISIONS = Set.of(DocumentStatus.ACCEPTED.name(), DocumentStatus.REJECTED.name());
    private static final String DOCUMENT_NOT_FOUND = "Document not found.";

    private final MerchantLookup merchantLookup;
    private final MerchantDocumentOwnership ownership;
    private final KycDocumentRepository kycDocumentRepository;
    private final MerchantOptionsService optionsService;
    private final MerchantProfileService profileService;
    private final KybDocumentMapper documentMapper;
    private final AuditWriter auditWriter;
    private final Clock clock;

    @Transactional
    public MerchantProfileResponse upload(long merchantId, DocumentUploadRequest request, AccessSession actor) {
        merchantLookup.require(merchantId);
        validateOwner(merchantId, request);
        validateDocumentType(request);
        validateFile(request.getFile());

        KycDocument document = documentMapper.toNewDocument(merchantId, request, DbTime.now(clock));
        requireNewFileUrl(document.getFileUrl());
        document = kycDocumentRepository.saveAndFlush(document);
        recordAudit(AuditAction.DOCUMENT_UPLOADED, merchantId, document.getId(), document.getStatus().name(), actor);
        return profileService.get(merchantId);
    }

    @Transactional
    public MerchantProfileResponse review(long merchantId, long documentId, DocumentReviewRequest request, AccessSession actor) {
        KycDocument document = requireMerchantDocument(merchantId, documentId);
        if (document.getStatus() != DocumentStatus.UPLOADED) {
            throw ValidationException.field("decision", "This document has already been reviewed.");
        }
        if (!REVIEW_DECISIONS.contains(request.decision())) {
            throw ValidationException.field("decision", "Use " + DocumentStatus.ACCEPTED + " or " + DocumentStatus.REJECTED + ".");
        }
        boolean rejected = DocumentStatus.REJECTED.name().equals(request.decision());
        String reason = rejected ? ReasonValidator.requireReason("reason", request.reason()) : null;

        document.setStatus(DocumentStatus.valueOf(request.decision()));
        document.setStatusDescription(reason);
        document.setReviewedAt(DbTime.now(clock));
        document.setUpdatedAt(DbTime.now(clock));
        kycDocumentRepository.save(document);
        recordAudit(AuditAction.DOCUMENT_REVIEWED, merchantId, documentId, document.getStatus().name(), actor);
        return profileService.get(merchantId);
    }

    @Transactional(readOnly = true)
    public DocumentFileLinkResponse fileLink(long merchantId, long documentId) {
        return new DocumentFileLinkResponse(requireMerchantDocument(merchantId, documentId).getFileUrl());
    }

    /** {@code ORGANISATION} documents have no person; {@code PERSON} documents need a person linked to the merchant. */
    private void validateOwner(long merchantId, DocumentUploadRequest request) {
        boolean isPersonDocument = request.getOwnerType() == DocumentOwnerType.PERSON;
        if (isPersonDocument && (request.getPersonId() == null || !ownership.isLinkedPerson(merchantId, request.getPersonId()))) {
            throw ValidationException.field("personId", "Choose a person linked to this merchant.");
        }
        if (!isPersonDocument && request.getPersonId() != null) {
            throw ValidationException.field("personId", "Leave personId empty for an organisation document.");
        }
    }

    private void validateDocumentType(DocumentUploadRequest request) {
        if (!optionsService.permitsDocumentType(request.getOwnerType(), request.getDocumentType())) {
            throw ValidationException.field("documentType", "Choose a supported document type.");
        }
    }

    /** The message doesn't say whose document it is: it may belong to another merchant. */
    private void requireNewFileUrl(String fileUrl) {
        if (kycDocumentRepository.existsByFileUrl(fileUrl)) {
            throw ValidationException.duplicate("file.url", "This file is already registered. Upload it again to get a new URL.");
        }
    }

    private static void validateFile(DocumentUploadRequest.FileReference file) {
        if (!ALLOWED_MIME_TYPES.contains(file.getMimeType())) {
            throw ValidationException.field("file.mimeType", "Use PDF, JPEG or PNG.");
        }
    }

    /** The document, if it belongs to this merchant or one of its linked people; 404 otherwise. */
    private KycDocument requireMerchantDocument(long merchantId, long documentId) {
        merchantLookup.require(merchantId);
        KycDocument document = kycDocumentRepository.findByIdAndDeletedFalse(documentId)
                .orElseThrow(() -> new NotFoundException(DOCUMENT_NOT_FOUND));
        if (!ownership.belongsToMerchant(document, merchantId)) {
            throw new NotFoundException(DOCUMENT_NOT_FOUND);
        }
        return document;
    }

    private void recordAudit(AuditAction action, long merchantId, long documentId, String status, AccessSession actor) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(action)
                .aboutMerchant(merchantId)
                .newValues(Map.of(AuditFields.DOCUMENT_ID, documentId, AuditFields.STATUS, status))
                .build());
    }
}

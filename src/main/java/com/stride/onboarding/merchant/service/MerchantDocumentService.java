package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.dto.DocumentFileLinkDto;
import com.stride.onboarding.merchant.dto.DocumentReviewRequest;
import com.stride.onboarding.merchant.dto.DocumentUploadRequest;
import com.stride.onboarding.merchant.dto.MerchantProfileDto;
import com.stride.onboarding.merchant.mapper.KybDocumentMapper;
import com.stride.onboarding.merchant.model.KycDocument;
import com.stride.onboarding.merchant.model.MerchantCodes;
import com.stride.onboarding.merchant.repository.KycDocumentRepository;
import com.stride.onboarding.merchant.repository.OrganisationPersonRepository;
import com.stride.onboarding.shared.audit.AuditAction;
import com.stride.onboarding.shared.audit.AuditFields;
import com.stride.onboarding.shared.audit.AuditWriter;
import com.stride.onboarding.shared.audit.Auditable;
import com.stride.onboarding.shared.dto.AccessSession;
import com.stride.onboarding.shared.dto.AuditEntry;
import com.stride.onboarding.shared.exception.NotFoundException;
import com.stride.onboarding.shared.exception.ValidationException;
import com.stride.onboarding.shared.model.StatusCodes;
import com.stride.onboarding.shared.util.DbTime;
import com.stride.onboarding.shared.validation.ReasonValidator;
import java.time.Clock;
import java.util.Map;
import java.util.Objects;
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
    private static final Set<String> REVIEW_DECISIONS = Set.of(StatusCodes.ACCEPTED, StatusCodes.REJECTED);
    private static final String DOCUMENT_NOT_FOUND = "Document not found.";

    private final MerchantLookup merchantLookup;
    private final OrganisationPersonRepository organisationPersonRepository;
    private final KycDocumentRepository kycDocumentRepository;
    private final MerchantOptionsService optionsService;
    private final MerchantProfileService profileService;
    private final KybDocumentMapper documentMapper;
    private final AuditWriter auditWriter;
    private final Clock clock;

    @Auditable
    @Transactional
    public MerchantProfileDto upload(final long merchantId, final DocumentUploadRequest request, final AccessSession actor) {
        merchantLookup.require(merchantId);
        validateOwner(merchantId, request);
        validateDocumentType(request);
        validateFile(request.file());

        KycDocument document = kycDocumentRepository.saveAndFlush(documentMapper.toNewDocument(merchantId, request, DbTime.now(clock)));
        recordAudit(AuditAction.DOCUMENT_UPLOADED, merchantId, document.getId(), document.getStatus(), actor);
        return profileService.get(merchantId);
    }

    @Auditable
    @Transactional
    public MerchantProfileDto review(final long merchantId, final long documentId, final DocumentReviewRequest request,
                                     final AccessSession actor) {
        KycDocument document = requireMerchantDocument(merchantId, documentId, true);
        if (!StatusCodes.UPLOADED.equals(document.getStatus())) {
            throw ValidationException.field("decision", "This document has already been reviewed.");
        }
        if (!REVIEW_DECISIONS.contains(request.decision())) {
            throw ValidationException.field("decision", "Use " + StatusCodes.ACCEPTED + " or " + StatusCodes.REJECTED + ".");
        }
        boolean rejected = StatusCodes.REJECTED.equals(request.decision());
        String reason = rejected ? ReasonValidator.requireReason("reason", request.reason()) : null;

        document.setStatus(request.decision());
        document.setStatusDescription(reason);
        document.setReviewedAt(DbTime.now(clock));
        document.setUpdatedAt(DbTime.now(clock));
        kycDocumentRepository.save(document);
        recordAudit(AuditAction.DOCUMENT_REVIEWED, merchantId, documentId, document.getStatus(), actor);
        return profileService.get(merchantId);
    }

    @Transactional(readOnly = true)
    public DocumentFileLinkDto fileLink(final long merchantId, final long documentId) {
        return new DocumentFileLinkDto(requireMerchantDocument(merchantId, documentId, false).getFileUrl());
    }

    /** {@code ORGANISATION} documents have no person; {@code PERSON} documents need a person linked to the merchant. */
    private void validateOwner(final long merchantId, final DocumentUploadRequest request) {
        if (!MerchantCodes.DOCUMENT_OWNER_TYPES.contains(request.ownerType())) {
            throw ValidationException.field("owner_type", "Use " + MerchantCodes.ORGANISATION + " or " + MerchantCodes.PERSON + ".");
        }
        boolean isPersonDocument = MerchantCodes.PERSON.equals(request.ownerType());
        if (isPersonDocument && (request.personId() == null || !isLinkedPerson(merchantId, request.personId()))) {
            throw ValidationException.field("person_id", "Choose a person linked to this merchant.");
        }
        if (!isPersonDocument && request.personId() != null) {
            throw ValidationException.field("person_id", "Leave person_id empty for an organisation document.");
        }
    }

    private void validateDocumentType(final DocumentUploadRequest request) {
        if (!optionsService.permitsDocumentType(request.ownerType(), request.documentType())) {
            throw ValidationException.field("document_type", "Choose a supported document type.");
        }
    }

    private static void validateFile(final DocumentUploadRequest.FileReference file) {
        if (!ALLOWED_MIME_TYPES.contains(file.mimeType())) {
            throw ValidationException.field("file.mime_type", "Use PDF, JPEG or PNG.");
        }
    }


    /** The document, if it belongs to this merchant or one of its linked people; 404 otherwise. */
    private KycDocument requireMerchantDocument(final long merchantId, final long documentId, final boolean lockForUpdate) {
        merchantLookup.require(merchantId);
        KycDocument document = (lockForUpdate
                ? kycDocumentRepository.lockActiveById(documentId)
                : kycDocumentRepository.findByIdAndDeletedFalse(documentId))
                .orElseThrow(() -> new NotFoundException(DOCUMENT_NOT_FOUND));
        boolean ownedByMerchant = Objects.equals(document.getOrganisationId(), merchantId);
        boolean ownedByLinkedPerson = document.getPersonId() != null && isLinkedPerson(merchantId, document.getPersonId());
        if (!ownedByMerchant && !ownedByLinkedPerson) {
            throw new NotFoundException(DOCUMENT_NOT_FOUND);
        }
        return document;
    }

    private boolean isLinkedPerson(final long merchantId, final long personId) {
        return organisationPersonRepository.existsByOrganisationIdAndPerson_IdAndDeletedFalse(merchantId, personId);
    }

    private void recordAudit(final AuditAction action, final long merchantId, final long documentId, final String status,
                             final AccessSession actor) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(action)
                .aboutMerchant(merchantId)
                .newValues(Map.of(AuditFields.DOCUMENT_ID, documentId, AuditFields.STATUS, status))
                .build());
    }
}

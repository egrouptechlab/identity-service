package com.stride.identity.merchant.mapper;

import com.stride.identity.merchant.model.DocumentOwnerType;

import com.stride.identity.merchant.dto.DocumentUploadRequest;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.platform.reference.StatusCodes;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * Converts KYB documents: an upload request (which carries the file's URL, never its bytes) into a
 * new {@code kyc_document} row, and a row into the profile DTO.
 */
@Component
public class KybDocumentMapper {

    /** A new document, {@code UPLOADED} until it is reviewed. */
    public KycDocument toNewDocument(final long merchantId, final DocumentUploadRequest request, final Instant now) {
        boolean isOrganisationDocument = request.getOwnerType() == DocumentOwnerType.ORGANISATION;
        KycDocument document = new KycDocument();
        document.setOrganisationId(isOrganisationDocument ? merchantId : null);
        document.setPersonId(request.getPersonId());
        document.setDocumentType(request.getDocumentType());
        document.setDocumentNumber(request.getDocumentNumber());
        document.setFileUrl(request.getFile().getUrl().trim());
        document.setMimeType(request.getFile().getMimeType());
        document.setFileSizeBytes(request.getFile().getSizeBytes());
        document.setStatus(StatusCodes.UPLOADED);
        document.setCreatedAt(now);
        document.setUpdatedAt(now);
        return document;
    }

    /**
     * @param ownerName  the merchant's trading name, or the linked person's name
     * @param uploadedBy name of whoever uploaded it, from the audit log
     * @param reviewedBy name of whoever reviewed it, from the audit log
     */
    public MerchantProfileResponse.Document toDocumentResponse(final KycDocument document, final String ownerName,
                                                     final String uploadedBy, final String reviewedBy) {
        return MerchantProfileResponse.Document.builder()
                .id(document.getId())
                .ownerType(document.getOrganisationId() == null ? DocumentOwnerType.PERSON : DocumentOwnerType.ORGANISATION)
                .personId(document.getPersonId())
                .ownerName(ownerName)
                .documentType(document.getDocumentType())
                .documentNumber(document.getDocumentNumber())
                .mimeType(document.getMimeType())
                .fileSizeBytes(document.getFileSizeBytes())
                .status(document.getStatus())
                .statusDescription(document.getStatusDescription())
                .uploadedBy(uploadedBy)
                .reviewedBy(reviewedBy)
                .reviewedAt(document.getReviewedAt())
                .createdAt(document.getCreatedAt())
                .updatedAt(document.getUpdatedAt())
                .build();
    }
}

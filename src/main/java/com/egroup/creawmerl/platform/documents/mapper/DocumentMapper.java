package com.egroup.creawmerl.platform.documents.mapper;

import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.dto.RequiredDocumentResponseDto;
import com.egroup.creawmerl.platform.documents.model.Document;
import com.egroup.creawmerl.platform.documents.model.RequiredDocumentStatus;
import org.springframework.stereotype.Component;


/** Converts documents to DTOs; only {@link #toDownloadDto} exposes the file URL. */
@Component
public class DocumentMapper {

    /** The row without {@code file_url}: the file is reached only through a download. */
    public DocumentResponseDto toDto(final Document document) {
        return builder(document).build();
    }

    /** The row with {@code file_url}, for an audited download. */
    public DocumentResponseDto toDownloadDto(final Document document) {
        return builder(document).fileUrl(document.getFileUrl()).build();
    }

    public RequiredDocumentResponseDto toRequiredDto(final String documentType, final RequiredDocumentStatus status) {
        return new RequiredDocumentResponseDto(documentType, status);
    }

    private static DocumentResponseDto.DocumentResponseDtoBuilder builder(final Document document) {
        return DocumentResponseDto.builder()
                .id(document.getId())
                .createdAt(document.getCreatedAt())
                .updatedAt(document.getUpdatedAt())
                .status(document.getStatus())
                .statusDescription(document.getStatusDescription())
                .deleted(document.isDeleted())
                .ownerType(document.getOwnerType())
                .ownerId(document.getOwnerId())
                .participantId(document.getParticipantId())
                .documentType(document.getDocumentType())
                .pageCount(document.getPageCount())
                .deferred(document.isDeferred())
                .verificationStatus(document.getVerificationStatus())
                .capturedBy(document.getCapturedBy())
                .verifiedBy(document.getVerifiedBy())
                .verifiedAt(document.getVerifiedAt());
    }
}

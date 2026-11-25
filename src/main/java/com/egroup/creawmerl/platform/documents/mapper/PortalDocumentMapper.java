package com.egroup.creawmerl.platform.documents.mapper;

import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.dto.PortalDocumentResponseDto;
import org.springframework.stereotype.Component;

/** Reshapes a {@link DocumentResponseDto} into the camelCase {@link PortalDocumentResponseDto} these routes return. */
@Component
public class PortalDocumentMapper {

    public PortalDocumentResponseDto toDto(final DocumentResponseDto document) {
        return PortalDocumentResponseDto.builder()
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
                .verificationStatus(document.getVerificationStatus())
                .capturedBy(document.getCapturedBy())
                .verifiedBy(document.getVerifiedBy())
                .verifiedAt(document.getVerifiedAt())
                .fileUrl(document.getFileUrl())
                .build();
    }
}

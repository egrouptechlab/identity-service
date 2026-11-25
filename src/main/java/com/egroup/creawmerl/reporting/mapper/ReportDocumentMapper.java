package com.egroup.creawmerl.reporting.mapper;

import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.reporting.dto.ReportDocumentResponseDto;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class ReportDocumentMapper {
    public ReportDocumentResponseDto toDto(final DocumentResponseDto document) {
        return ReportDocumentResponseDto.builder()
                .id(document.getId())
                .createdAt(document.getCreatedAt())
                .updatedAt(document.getUpdatedAt())
                .status(document.getStatus())
                .statusDescription(document.getStatusDescription())
                .deleted(document.isDeleted())
                .ownerType(document.getOwnerType().name().toLowerCase(Locale.ROOT))
                .ownerId(document.getOwnerId())
                .participantId(document.getParticipantId())
                .documentType(document.getDocumentType().toLowerCase(Locale.ROOT))
                .pageCount(document.getPageCount())
                .verificationStatus(document.getVerificationStatus().name())
                .fileUrl(document.getFileUrl())
                .build();
    }
}

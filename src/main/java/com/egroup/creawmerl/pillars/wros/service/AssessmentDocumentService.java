package com.egroup.creawmerl.pillars.wros.service;

import com.egroup.creawmerl.pillars.wros.dto.AddAssessmentDocumentDto;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AssessmentDocumentService {

    private final AssessmentQueryService queryService;
    private final DocumentCaptureService documentCaptureService;
    private final WrosAccess access;

    @Auditable
    @Transactional
    public DocumentResponseDto addDocument(final AddAssessmentDocumentDto dto) {
        if (!"organisation_assessment".equals(dto.ownerType())) {
            throw ValidationException.field("owner_type", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        var assessment = queryService.findLiveAssessment(dto.ownerId());
        int pillarId = access.requireRow(PermissionCode.RECORD_WRITE);
        return documentCaptureService.addDocument(
                new DocumentOwnerDto(DocumentOwnerType.ORGANISATION_ASSESSMENT, assessment.getId(), null),
                pillarId, dto.documentType(), dto.fileUrl());
    }
}

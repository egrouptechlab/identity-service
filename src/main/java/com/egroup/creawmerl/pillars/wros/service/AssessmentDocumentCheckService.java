package com.egroup.creawmerl.pillars.wros.service;

import com.egroup.creawmerl.pillars.wros.dto.AssessmentCheckResponseDto;
import com.egroup.creawmerl.pillars.wros.dto.CreateAssessmentCheckDto;
import com.egroup.creawmerl.pillars.wros.dto.UpdateAssessmentCheckDto;
import com.egroup.creawmerl.pillars.wros.mapper.AssessmentMapper;
import com.egroup.creawmerl.pillars.wros.model.AssessmentDocumentCheck;
import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessment;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentDocumentCheckRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AssessmentDocumentCheckService {

    private final AssessmentDocumentCheckRepository checkRepository;
    private final AssessmentQueryService queryService;
    private final AssessmentMapper assessmentMapper;
    private final DocumentQueryService documentQueryService;
    private final WrosAccess access;

    @Auditable
    @Transactional
    public AssessmentCheckResponseDto createCheck(final CreateAssessmentCheckDto dto) {
        OrganisationAssessment assessment = queryService.findLiveAssessment(dto.assessmentId());
        access.requireRow(PermissionCode.RECORD_WRITE);
        AssessmentDocumentCheck check = assessmentMapper.toNewCheck(dto);
        checkRepository.saveAndFlush(check);
        log.info("[WRO][DocumentCheck] check created: checkId={}, assessmentId={}", check.getId(), assessment.getId());
        return assessmentMapper.toCheckResponse(check);
    }

    @Auditable(payloadIndex = 1)
    @Transactional
    public AssessmentCheckResponseDto markObtained(final int checkId, final UpdateAssessmentCheckDto dto) {
        AssessmentDocumentCheck check = checkRepository.findByIdAndDeletedFalse(checkId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        OrganisationAssessment assessment = queryService.findLiveAssessment(check.getAssessmentId());
        access.requireRow(PermissionCode.RECORD_UPDATE);
        if (!"obtained".equals(dto.documentCheckStatus())) {
            throw ValidationException.field("document_check_status", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        documentQueryService.requireUploadedDocument(dto.documentId(), DocumentOwnerType.ORGANISATION_ASSESSMENT,
                assessment.getId());
        assessmentMapper.markObtained(check, dto.documentId());
        checkRepository.saveAndFlush(check);
        log.info("[WRO][DocumentCheck] document obtained: checkId={}, assessmentId={}, documentId={}", checkId, assessment.getId(), dto.documentId());
        return assessmentMapper.toCheckResponse(check);
    }
}

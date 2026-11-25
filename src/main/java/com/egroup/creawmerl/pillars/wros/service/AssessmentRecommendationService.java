package com.egroup.creawmerl.pillars.wros.service;

import com.egroup.creawmerl.pillars.wros.dto.AssessmentResponseDto;
import com.egroup.creawmerl.pillars.wros.dto.UpdateAssessmentDto;
import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessment;
import com.egroup.creawmerl.pillars.wros.repository.OrganisationAssessmentRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.participants.dto.OrganisationAssessmentDto;
import com.egroup.creawmerl.platform.participants.service.organisation.OrganisationQueryService;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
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
public class AssessmentRecommendationService {

    private final OrganisationAssessmentRepository assessmentRepository;
    private final AssessmentQueryService queryService;
    private final OrganisationQueryService organisationQueryService;
    private final WrosAccess access;

    @Auditable(payloadIndex = 1)
    @Transactional
    public AssessmentResponseDto updateRecommendation(final int assessmentId, final UpdateAssessmentDto dto) {
        OrganisationAssessment assessment = queryService.findLiveAssessment(assessmentId);
        access.requireRow(PermissionCode.RECORD_UPDATE);
        boolean proposal = dto.proposedRecommendation() != null;
        boolean approval = dto.overallRecommendation() != null;
        if (proposal == approval) {
            throw ValidationException.field("recommendation", "Provide exactly one recommendation to update.");
        }
        if (proposal) {
            assessment.setProposedRecommendation(dto.proposedRecommendation());
        } else {
            if (assessment.getRecordedBy() != null && assessment.getRecordedBy() == CurrentUser.requireId()) {
                throw new ForbiddenException(UserMessages.NO_PERMISSION);
            }
            assessment.setOverallRecommendation(dto.overallRecommendation());
            organisationQueryService.updateDueDiligenceStatus(assessment.getOrganisationId(),
                    OrganisationAssessmentDto.DUE_DILIGENCE_PASSED);
        }
        assessmentRepository.saveAndFlush(assessment);
        log.info("[WRO][Assessment] recommendation updated: assessmentId={}, organisationId={}, approved={}", assessmentId, assessment.getOrganisationId(), approval);
        return queryService.toWriteResponse(assessment);
    }
}

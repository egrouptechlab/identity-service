package com.egroup.creawmerl.pillars.wros.service;

import com.egroup.creawmerl.pillars.wros.dto.AssessmentResponseDto;
import com.egroup.creawmerl.pillars.wros.dto.CreateAssessmentDto;
import com.egroup.creawmerl.pillars.wros.mapper.AssessmentMapper;
import com.egroup.creawmerl.pillars.wros.model.AssessmentInstrument;
import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessment;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentInstrumentRepository;
import com.egroup.creawmerl.pillars.wros.repository.OrganisationAssessmentRepository;
import com.egroup.creawmerl.platform.participants.dto.OrganisationAssessmentDto;
import com.egroup.creawmerl.platform.participants.service.organisation.OrganisationQueryService;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AssessmentIntakeService {

    private final OrganisationAssessmentRepository assessmentRepository;
    private final AssessmentInstrumentRepository instrumentRepository;
    private final OrganisationQueryService organisationQueryService;
    private final AssessmentMapper assessmentMapper;
    private final AssessmentQueryService queryService;
    private final WrosAccess access;

    @Auditable
    @Transactional
    public AssessmentResponseDto createAssessment(final CreateAssessmentDto dto) {
        access.require(PermissionCode.RECORD_WRITE);
        Map<Integer, OrganisationAssessmentDto> organisations = organisationQueryService.findForAssessments(List.of(dto.organisationId()));
        OrganisationAssessmentDto organisation = organisations.get(dto.organisationId());
        if (organisation == null) throw new NotFoundException(UserMessages.NOT_FOUND);
        AssessmentInstrument instrument = instrumentRepository.findByIdAndDeletedFalseAndStatus(dto.instrumentId(), "ACTIVE")
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        OrganisationAssessment assessment = assessmentMapper.toNewAssessment(dto, CurrentUser.requireId());
        assessmentRepository.saveAndFlush(assessment);
        organisationQueryService.updateDueDiligenceStatus(organisation.id(), OrganisationAssessmentDto.DUE_DILIGENCE_IN_PROGRESS);
        log.info("[WRO][Assessment] assessment created, due diligence in progress: assessmentId={}, organisationId={}, instrumentId={}", assessment.getId(), organisation.id(), instrument.getId());
        return queryService.toWriteResponse(assessment);
    }
}

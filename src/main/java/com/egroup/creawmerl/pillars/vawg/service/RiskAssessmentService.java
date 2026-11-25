package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.pillars.vawg.dto.CreateRiskAssessmentDto;
import com.egroup.creawmerl.pillars.vawg.dto.RiskAssessmentResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.RiskAssessmentResultDto;
import com.egroup.creawmerl.pillars.vawg.mapper.RiskAssessmentMapper;
import com.egroup.creawmerl.pillars.vawg.model.RiskAssessment;
import com.egroup.creawmerl.pillars.vawg.repository.RiskAssessmentRepository;
import com.egroup.creawmerl.pillars.vawg.service.AssigneeChecks;
import com.egroup.creawmerl.pillars.vawg.service.RecordNameLookup;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/**
 * Records the app's {@code VAWG_RISK_ASSESSMENT} form (mobile contract, Records). The assessor must be in the
 * counsellors list, and the enrolment advances to the {@code RISK_ASSESSMENT} stage (never back). Needs
 * {@code RISK_ASSESSMENT_LOG} on VAWG. A {@code clientId} already recorded returns that assessment.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RiskAssessmentService {

    /** The stage a risk assessment advances the enrolment to. */
    static final String RISK_ASSESSMENT_STAGE = "RISK_ASSESSMENT";

    private final RiskAssessmentRepository assessmentRepository;
    private final VawgAccess access;
    private final AssigneeChecks assigneeChecks;
    private final StageEngine stageEngine;
    private final RecordNameLookup nameLookup;
    private final RiskAssessmentMapper assessmentMapper;

    @Auditable
    @Transactional
    public RiskAssessmentResultDto recordAssessment(final CreateRiskAssessmentDto dto, final Instant occurredAt) {
        int pillarId = access.requireActivePillar();
        Optional<RiskAssessment> earlier = assessmentRepository.findByClientId(dto.getClientId().toString());
        if (earlier.isPresent()) {
            log.debug("[VAWG][RiskAssessment] replayed field assessment, returning the earlier one: assessmentId={}", earlier.get().getId());
            return new RiskAssessmentResultDto(toResponseDto(requireSameEnrollment(earlier.get(), dto.getEnrollmentId())), false);
        }
        access.requireEnrollment(dto.getEnrollmentId(), pillarId);
        assigneeChecks.requirePerson("assessedBy", AssigneeRole.COUNSELLOR, pillarId, dto.getAssessedByUserId(),
                dto.getAssessedByProfessionalId(), trimToNull(dto.getAssessedByName()), true);
        RiskAssessment assessment = assessmentRepository.saveAndFlush(assessmentMapper.toNewAssessment(dto));
        stageEngine.advanceTo(dto.getEnrollmentId(), RISK_ASSESSMENT_STAGE, SourceChannel.MOBILE, occurredAt);
        log.info("[VAWG][RiskAssessment] assessment recorded: assessmentId={}, enrollmentId={}, riskLevel={}", assessment.getId(), dto.getEnrollmentId(), assessment.getRiskLevel());
        return new RiskAssessmentResultDto(toResponseDto(assessment), true);
    }

    private RiskAssessmentResponseDto toResponseDto(final RiskAssessment assessment) {
        return assessmentMapper.toDto(assessment, nameLookup.findNames(List.of(assessment.getEnrollmentId()),
                Collections.singletonList(assessment.getAssessedByUserId()), Collections.singletonList(assessment.getAssessedByProfessionalId())));
    }

    /** A replayed {@code clientId} must be the same enrolment's assessment; another's → 422. */
    private static RiskAssessment requireSameEnrollment(final RiskAssessment earlier, final int enrollmentId) {
        if (earlier.getEnrollmentId() != enrollmentId) {
            throw ValidationException.duplicate("clientId", "This clientId was already used for another record.");
        }
        return earlier;
    }
}

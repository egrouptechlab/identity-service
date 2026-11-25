package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.enrolment.dto.ProgressDto;
import com.egroup.creawmerl.platform.enrolment.service.PillarEnrollmentExtension;
import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.mapper.VawgEnrollmentMapper;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSession;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.pillars.vawg.model.RiskAssessment;
import com.egroup.creawmerl.pillars.vawg.model.RiskLevel;
import com.egroup.creawmerl.pillars.vawg.repository.CounsellingSessionRepository;
import com.egroup.creawmerl.pillars.vawg.repository.LegalCaseRepository;
import com.egroup.creawmerl.pillars.vawg.repository.MediationCaseRepository;
import com.egroup.creawmerl.pillars.vawg.repository.RiskAssessmentRepository;
import com.egroup.creawmerl.pillars.vawg.service.ServicePathService;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * VAWG's part in its enrolments, which {@code enrolment} asks for through {@link PillarEnrollmentExtension}: the
 * service paths ({@link ServicePathService}), the {@code COUNSELLING_SESSIONS} progress, and the register's
 * counselling, legal-case and mediation summary. Every call runs in the enrolment's transaction or read.
 */
@Component
@RequiredArgsConstructor
public class VawgEnrollmentExtension implements PillarEnrollmentExtension {

    private final ServicePathService servicePathService;
    private final CounsellingSessionRepository counsellingRepository;
    private final LegalCaseRepository legalCaseRepository;
    private final MediationCaseRepository mediationCaseRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final RecordNameLookup nameLookup;
    private final VawgEnrollmentMapper enrollmentMapper;

    @Override
    public String pillarCode() {
        return CaseType.PILLAR_CODE;
    }

    @Override
    public void onEnrolled(final int enrollmentId, final Map<String, Object> answers, final Instant enrolledAt) {
        servicePathService.onEnrolled(enrollmentId, answers, enrolledAt);
    }

    @Override
    public void addServicePath(final int enrollmentId, final String pathCode, final Instant occurredAt) {
        servicePathService.addServicePath(enrollmentId, pathCode, occurredAt);
    }

    @Override
    public void onStageClosed(final int enrollmentId, final String stageCode, final String outcomeCode, final Instant occurredAt) {
        servicePathService.onStageClosed(enrollmentId, stageCode, outcomeCode, occurredAt);
    }

    @Override
    public List<String> findOpenServicePaths(final int enrollmentId) {
        return servicePathService.findOpenServicePaths(enrollmentId);
    }

    @Override
    public List<ProgressDto> findProgress(final int enrollmentId) {
        return List.of(enrollmentMapper.toCounsellingProgress(counsellingRepository.findByEnrollmentIdAndDeletedFalseOrderBySessionNoAsc(enrollmentId)));
    }

    @Override
    public Map<Integer, Map<String, Object>> findRegisterFields(final Collection<Integer> enrollmentIds) {
        Map<Integer, List<CounsellingSession>> sessions = counsellingRepository.findByEnrollmentIdInAndDeletedFalse(enrollmentIds).stream()
                .collect(Collectors.groupingBy(CounsellingSession::getEnrollmentId));
        Map<Integer, List<LegalCase>> legalCases = legalCaseRepository.findByEnrollmentIdInAndDeletedFalse(enrollmentIds).stream()
                .collect(Collectors.groupingBy(LegalCase::getEnrollmentId));
        Map<Integer, List<MediationCase>> mediations = mediationCaseRepository.findByEnrollmentIdInAndDeletedFalse(enrollmentIds).stream()
                .collect(Collectors.groupingBy(MediationCase::getEnrollmentId));
        Map<Integer, RiskAssessment> latestRisk = riskAssessmentRepository.findLatestByEnrollmentIdIn(enrollmentIds).stream()
                .collect(Collectors.toMap(RiskAssessment::getEnrollmentId, Function.identity()));
        RecordNamesDto names = nameLookup.findNames(List.of(), sessions.values().stream().flatMap(List::stream).map(CounsellingSession::getCounsellorUserId).toList(),
                sessions.values().stream().flatMap(List::stream).map(CounsellingSession::getCounsellorProfessionalId).toList());

        Map<Integer, Map<String, Object>> fields = new HashMap<>();
        for (Integer enrollmentId : enrollmentIds) {
            fields.put(enrollmentId, enrollmentMapper.toRegisterFields(sessions.getOrDefault(enrollmentId, List.of()),
                    legalCases.getOrDefault(enrollmentId, List.of()), mediations.getOrDefault(enrollmentId, List.of()), names,
                    latestRisk.get(enrollmentId)));
        }
        return fields;
    }

    /** Enrolment ids whose latest risk assessment is one of {@code levels}; 422 for a level not in {@code RiskLevel}. */
    @Override
    public Set<Integer> findEnrollmentIdsWithRiskLevel(final Set<String> levels) {
        Set<RiskLevel> parsed = levels.stream().map(VawgEnrollmentExtension::requireRiskLevel).collect(Collectors.toSet());
        return riskAssessmentRepository.findEnrollmentIdsWithLatestRiskLevelIn(parsed);
    }

    private static RiskLevel requireRiskLevel(final String level) {
        try {
            return RiskLevel.valueOf(level);
        } catch (IllegalArgumentException exception) {
            throw ValidationException.field("latestRiskLevel", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
    }
}

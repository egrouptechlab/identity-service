package com.egroup.creawmerl.pillars.wros.service;

import com.egroup.creawmerl.pillars.wros.dto.AssessmentScoreResponseDto;
import com.egroup.creawmerl.pillars.wros.dto.CreateAssessmentScoreDto;
import com.egroup.creawmerl.pillars.wros.mapper.AssessmentMapper;
import com.egroup.creawmerl.pillars.wros.model.AssessmentCriterion;
import com.egroup.creawmerl.pillars.wros.model.AssessmentInstrument;
import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessment;
import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessmentScore;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentCriterionRepository;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentInstrumentRepository;
import com.egroup.creawmerl.pillars.wros.repository.OrganisationAssessmentScoreRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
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
public class AssessmentScoreService {

    private final OrganisationAssessmentScoreRepository scoreRepository;
    private final AssessmentCriterionRepository criterionRepository;
    private final AssessmentInstrumentRepository instrumentRepository;
    private final AssessmentQueryService queryService;
    private final AssessmentMapper assessmentMapper;
    private final WrosAccess access;

    @Auditable
    @Transactional
    public AssessmentScoreResponseDto recordScore(final CreateAssessmentScoreDto dto) {
        OrganisationAssessment assessment = queryService.findLiveAssessment(dto.assessmentId());
        access.requireRow(PermissionCode.RECORD_WRITE);
        AssessmentCriterion criterion = criterionRepository.findByIdAndDeletedFalse(dto.criterionId())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (!criterion.getInstrumentId().equals(assessment.getInstrumentId())) {
            throw ValidationException.field("criterion_id", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        if (scoreRepository.existsByAssessmentIdAndCriterionId(assessment.getId(), criterion.getId())) {
            throw ValidationException.duplicate("criterion_id", "A score for this criterion already exists.");
        }
        AssessmentInstrument instrument = instrumentRepository.findByIdAndDeletedFalse(assessment.getInstrumentId())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        requireScoreRange(dto.score(), criterion, instrument);
        OrganisationAssessmentScore score = assessmentMapper.toNewScore(dto);
        scoreRepository.saveAndFlush(score);
        log.info("[WRO][Score] score recorded: scoreId={}, assessmentId={}, criterionId={}", score.getId(), assessment.getId(), criterion.getId());
        return assessmentMapper.toScoreResponse(score, criterion);
    }

    private static void requireScoreRange(final int score, final AssessmentCriterion criterion, final AssessmentInstrument instrument) {
        int minimum = 1;
        int maximum = criterion.getMaxScore() == null ? Integer.MAX_VALUE : criterion.getMaxScore();
        String scale = instrument.getScoringScale();
        if (scale != null && !scale.isBlank()) {
            if (!scale.matches("\\d+-\\d+")) {
                log.error("[WRO][Score] instrument has a scoring scale that can't be read: instrumentId={}, scale={}", instrument.getId(), scale);
                throw new IllegalStateException("Unsupported WRO assessment scoring scale: " + scale);
            }
            String[] bounds = scale.split("-");
            minimum = Integer.parseInt(bounds[0]);
            maximum = Math.min(maximum, Integer.parseInt(bounds[1]));
        }
        if (score < minimum || score > maximum) {
            throw ValidationException.field("score", "Enter a score within the criterion's scoring range.");
        }
    }
}

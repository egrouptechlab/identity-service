package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.BdsVisitAnswersDto;
import com.egroup.creawmerl.pillars.wee.mapper.BdsMapper;
import com.egroup.creawmerl.pillars.wee.model.GraduationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeBdsVisit;
import com.egroup.creawmerl.pillars.wee.model.WeeGraduation;
import com.egroup.creawmerl.pillars.wee.repository.WeeBdsVisitRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGraduationRepository;
import com.egroup.creawmerl.pillars.wee.dto.BdsVisitRequestDto;
import com.egroup.creawmerl.pillars.wee.dto.WeeBdsVisitCaptureResultDto;
import com.egroup.creawmerl.pillars.wee.service.WeeEnrollmentAccess;
import com.egroup.creawmerl.pillars.wee.service.GrantApplicationQueryService;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * {@code WEE_BDS_VISIT} from the field app (mobile contract). The server numbers the visit per enrolment,
 * links the enrolment's grant award and works out the next follow-up date. A visit that recommends
 * graduation creates the enrolment's graduation, or returns a rejected one to {@code RECOMMENDED}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BdsVisitService {

    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    /** A graduation already under way, which a new recommendation leaves alone. */
    private static final Set<GraduationStatus> UNDER_WAY = EnumSet.of(GraduationStatus.RECOMMENDED, GraduationStatus.APPROVED, GraduationStatus.GRADUATED);

    private final WeeBdsVisitRepository visitRepository;
    private final WeeGraduationRepository graduationRepository;
    private final WeeEnrollmentAccess enrollmentAccess;
    private final GrantApplicationQueryService grantQueryService;
    private final StageEngine stageEngine;
    private final BdsMapper bdsMapper;

    /** The saved visit; a replayed {@code clientId} returns the first; 422 for an answer that fails its rule. */
    @Auditable(payloadIndex = 2)
    @Transactional
    public WeeBdsVisitCaptureResultDto recordVisit(final int participantId, final String pillar, final BdsVisitRequestDto request) {
        LiveEnrollmentDto enrollment = enrollmentAccess.requireParticipantWEEEnrollment(participantId, pillar);
        BdsVisitAnswersDto answers = request.getAnswers();
        Optional<WeeBdsVisit> replay = visitRepository.findByClientId(request.getClientId().toString());
        if (replay.isPresent()) {
            log.debug("[WEE][BdsVisit] replayed field visit, returning the earlier one: visitId={}", replay.get().getId());
            if (!enrollment.id().equals(replay.get().getEnrollmentId())) {
                throw ValidationException.duplicate("clientId", "This clientId belongs to another participant's visit.");
            }
            return bdsMapper.toVisitResult(replay.get(), false);
        }

        WeeBdsVisit visit = bdsMapper.toNewVisit(enrollment.id(), request.getClientId().toString(), answers);
        visit.setVisitNo(visitRepository.findLastVisitNo(enrollment.id()) + 1);
        visit.setGrantAwardId(grantQueryService.findAwardIdOfEnrollment(enrollment.id()).orElse(null));
        if (visit.getNextFollowUp() != null) {
            LocalDate from = visit.getVisitDate() != null ? visit.getVisitDate() : request.getOccurredAt().atZone(NAIROBI).toLocalDate();
            visit.setNextFollowUpDate(from.plusDays(visit.getNextFollowUp().getDays()));
        }
        visitRepository.saveAndFlush(visit);
        log.info("[WEE][BdsVisit] visit recorded: visitId={}, enrollmentId={}, visitNo={}, recommendGraduation={}", visit.getId(), enrollment.id(), visit.getVisitNo(), visit.isRecommendGraduation());
        if (visit.isRecommendGraduation()) {
            recommendGraduation(visit, request.getOccurredAt());
        }
        stageEngine.recordActivity(enrollment.id(), request.getOccurredAt());
        return bdsMapper.toVisitResult(visit, true);
    }

    /** Creates the enrolment's graduation as {@code RECOMMENDED}, reopens a rejected one, and leaves one under way alone. */
    private void recommendGraduation(final WeeBdsVisit visit, final Instant occurredAt) {
        WeeGraduation graduation = graduationRepository.findByEnrollmentId(visit.getEnrollmentId()).orElseGet(WeeGraduation::new);
        if (graduation.getId() != null && !graduation.isDeleted() && UNDER_WAY.contains(graduation.getGraduationStatus())) {
            return;
        }
        graduation.setEnrollmentId(visit.getEnrollmentId());
        graduation.setGraduationStatus(GraduationStatus.RECOMMENDED);
        graduation.setRecommendedBy(CurrentUser.requireId());
        graduation.setRecommendedAt(occurredAt);
        graduation.setRecommendedInBdsVisitId(visit.getId());
        graduation.setRejectionReason(null);
        graduation.setDeleted(false);
        graduationRepository.saveAndFlush(graduation);
        log.info("[WEE][Graduation] graduation recommended by a BDS visit: graduationId={}, enrollmentId={}, visitId={}", graduation.getId(), visit.getEnrollmentId(), visit.getId());
    }
}

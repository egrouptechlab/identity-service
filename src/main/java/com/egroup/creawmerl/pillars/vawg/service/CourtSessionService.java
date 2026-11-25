package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.pillars.vawg.dto.CourtSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateCourtSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateCourtSessionDto;
import com.egroup.creawmerl.pillars.vawg.mapper.CourtSessionMapper;
import com.egroup.creawmerl.pillars.vawg.model.CourtSession;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionOutcome;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionType;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.repository.CourtSessionRepository;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Logs, corrects and removes court sittings (portal contract, Business rules): the server numbers them per case
 * (removed ones count), nothing changes on a closed case, an adjourned sitting needs its reason and no other has
 * one, the next date isn't before the sitting, {@code JUDGMENT_DELIVERED} is only for a judgment sitting, and no
 * new sitting follows a delivered judgment (corrections still can). After every write the case's court summary
 * is recomputed ({@link CaseSummary}). Route permissions apply.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourtSessionService {

    private final CourtSessionRepository sessionRepository;
    private final LegalQueryService queryService;
    private final CaseSummary caseSummary;
    private final VawgAccess access;
    private final StageEngine stageEngine;
    private final CourtSessionMapper sessionMapper;
    private final Clock clock;

    @Auditable
    @Transactional
    public CourtSessionResponseDto logSession(final CreateCourtSessionDto dto) {
        access.requireActivePillar();
        LegalCase legalCase = queryService.findNamedCase(dto.getLegalCaseId());
        LegalCaseClosureService.requireOpen(legalCase);
        if (sessionRepository.existsByLegalCaseIdAndOutcomeAndDeletedFalse(legalCase.getId(), CourtSessionOutcome.JUDGMENT_DELIVERED)) {
            throw ValidationException.field("legalCaseId", "Judgment has been delivered on this case.");
        }
        CourtSession session = sessionMapper.toNewSession(dto, sessionRepository.findLastSessionNo(legalCase.getId()) + 1);
        requireSittingRules(session);
        sessionRepository.saveAndFlush(session);
        caseSummary.refresh(legalCase);
        log.info("[VAWG][CourtSession] sitting logged: sessionId={}, legalCaseId={}, sessionType={}, outcome={}, courtStatus={}", session.getId(), legalCase.getId(), session.getSessionType(), session.getOutcome(), legalCase.getCourtStatus());
        stageEngine.recordActivity(legalCase.getEnrollmentId(), clock.instant());
        return queryService.toSessionDto(session);
    }

    /** Corrects a sitting of an open case; it never moves to another case. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public CourtSessionResponseDto correctSession(final int sessionId, final UpdateCourtSessionDto dto) {
        access.requireActivePillar();
        CourtSession session = queryService.findSession(sessionId);
        LegalCase legalCase = queryService.findCase(session.getLegalCaseId());
        LegalCaseClosureService.requireOpen(legalCase);
        sessionMapper.applyCorrection(session, dto);
        requireSittingRules(session);
        sessionRepository.saveAndFlush(session);
        caseSummary.refresh(legalCase);
        log.info("[VAWG][CourtSession] sitting corrected: sessionId={}, legalCaseId={}, outcome={}, courtStatus={}", sessionId, legalCase.getId(), session.getOutcome(), legalCase.getCourtStatus());
        return queryService.toSessionDto(session);
    }

    /** Removes a sitting of an open case; its number stays used. */
    @Auditable(payloadIndex = -1)
    @Transactional
    public void removeSession(final int sessionId) {
        access.requireActivePillar();
        CourtSession session = queryService.findSession(sessionId);
        LegalCase legalCase = queryService.findCase(session.getLegalCaseId());
        LegalCaseClosureService.requireOpen(legalCase);
        session.setDeleted(true);
        sessionRepository.saveAndFlush(session);
        caseSummary.refresh(legalCase);
        log.info("[VAWG][CourtSession] sitting removed: sessionId={}, legalCaseId={}, courtStatus={}", sessionId, legalCase.getId(), legalCase.getCourtStatus());
    }

    /** 422 when the adjournment reason, the next date or a delivered judgment breaks the sitting rules. */
    private static void requireSittingRules(final CourtSession session) {
        boolean adjourned = session.getOutcome() == CourtSessionOutcome.ADJOURNED;
        if (adjourned && session.getAdjournmentReason() == null) {
            throw ValidationException.field("adjournmentReason", "Say why the sitting was adjourned.");
        }
        if (!adjourned && session.getAdjournmentReason() != null) {
            throw ValidationException.field("adjournmentReason", "Only an adjourned sitting has an adjournment reason.");
        }
        if (session.getNextSessionDate() != null && session.getNextSessionDate().isBefore(session.getSessionDate())) {
            throw ValidationException.field("nextSessionDate", "The next sitting can't be before this one.");
        }
        if (session.isJudgmentDelivered() && session.getSessionType() != CourtSessionType.JUDGMENT) {
            throw ValidationException.field("outcome", "Only a judgment sitting delivers judgment.");
        }
    }
}

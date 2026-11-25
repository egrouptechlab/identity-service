package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.pillars.vawg.model.CourtSession;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionType;
import com.egroup.creawmerl.pillars.vawg.model.CourtStatus;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.repository.CourtSessionRepository;
import com.egroup.creawmerl.pillars.vawg.repository.LegalCaseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * Keeps a legal case's court summary in step with its live sittings, after every sitting write (portal contract,
 * Business rules). The latest sitting (newest date, then highest number) sets {@code courtStatus} and
 * {@code nextCourtDate}; {@code rulingDate} is the delivered judgment's date. A closed case stays closed, and a
 * case without sittings keeps its values. The case's change is audited as its own row.
 */
@Component
@RequiredArgsConstructor
class CaseSummary {

    private static final Comparator<CourtSession> LATEST_LAST =
            Comparator.comparing(CourtSession::getSessionDate).thenComparing(CourtSession::getSessionNo);

    private final CourtSessionRepository sessionRepository;
    private final LegalCaseRepository caseRepository;

    void refresh(final LegalCase legalCase) {
        List<CourtSession> sessions = sessionRepository.findByLegalCaseIdInAndDeletedFalseOrderBySessionNoAsc(List.of(legalCase.getId()));
        if (sessions.isEmpty() || legalCase.isClosed()) return;
        CourtSession latest = sessions.stream().max(LATEST_LAST).orElseThrow();
        legalCase.setCourtStatus(statusAfter(latest));
        legalCase.setNextCourtDate(latest.getNextSessionDate());
        legalCase.setRulingDate(sessions.stream().filter(CourtSession::isJudgmentDelivered).map(CourtSession::getSessionDate).findFirst().orElse(null));
        caseRepository.save(legalCase);
    }

    /** {@code PLEA} → plea taken, {@code MENTION} → mention, {@code HEARING} or an undelivered judgment → in hearing. */
    private static CourtStatus statusAfter(final CourtSession latest) {
        if (latest.isJudgmentDelivered()) return CourtStatus.JUDGMENT_DELIVERED;
        CourtSessionType type = latest.getSessionType();
        return switch (type) {
            case PLEA -> CourtStatus.PLEA_TAKEN;
            case MENTION -> CourtStatus.MENTION;
            case HEARING, JUDGMENT -> CourtStatus.IN_HEARING;
        };
    }
}

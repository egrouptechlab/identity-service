package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.pillars.vawg.dto.CloseLegalCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseResponseDto;
import com.egroup.creawmerl.pillars.vawg.model.CourtStatus;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.repository.LegalCaseRepository;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/**
 * Closes legal cases: {@code courtStatus} becomes {@code CLOSED} with the closing date (not before the case opened),
 * and the outcome notes when sent. A closed case is locked: nothing on it can be logged, corrected or removed.
 * Needs {@code CASE_CLOSE} on VAWG.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LegalCaseClosureService {

    private final LegalCaseRepository caseRepository;
    private final LegalQueryService queryService;
    private final VawgAccess access;

    @Auditable(payloadIndex = 1)
    @Transactional
    public LegalCaseResponseDto closeCase(final int caseId, final CloseLegalCaseDto dto) {
        access.requireActivePillar();
        LegalCase legalCase = queryService.findCase(caseId);
        requireOpen(legalCase);
        if (dto.closedDate().isBefore(legalCase.getOpenedDate())) {
            throw ValidationException.field("closedDate", "A case can't close before it opened.");
        }
        legalCase.setCourtStatus(CourtStatus.CLOSED);
        legalCase.setClosedDate(dto.closedDate());
        if (dto.outcomeNotes() != null) legalCase.setOutcomeNotes(trimToNull(dto.outcomeNotes()));
        caseRepository.save(legalCase);
        log.info("[VAWG][LegalCase] case closed: legalCaseId={}, enrollmentId={}", caseId, legalCase.getEnrollmentId());
        return queryService.toCaseDto(legalCase);
    }

    /** 422 for a closed case: nothing on it can change. */
    static void requireOpen(final LegalCase legalCase) {
        if (legalCase.isClosed()) {
            throw ValidationException.field("legalCaseId", "This legal case is closed.");
        }
    }
}

package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.pillars.vawg.dto.CloseMediationCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateMediationCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationCaseResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateMediationCaseDto;
import com.egroup.creawmerl.pillars.vawg.mapper.MediationCaseMapper;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCaseOutcome;
import com.egroup.creawmerl.pillars.vawg.repository.MediationCaseRepository;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/**
 * Opens, corrects and closes mediations (portal contract, Business rules). A mediation opens with no outcome;
 * closing sets the outcome and date together ({@code RESOLVED} with the agreement's terms, no other outcome with
 * them), and a closed mediation can't change. It becomes {@code ESCALATED} only when a legal case is opened from
 * it ({@link #escalate}). Route permissions apply; each write is one transaction with its audit rows.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MediationCaseService {

    private final MediationCaseRepository caseRepository;
    private final MediationQueryService queryService;
    private final VawgAccess access;
    private final StageEngine stageEngine;
    private final MediationCaseMapper caseMapper;
    private final Clock clock;

    /** Opens a mediation from the portal; 422 for an enrolment that isn't a live VAWG one. */
    @Auditable
    @Transactional
    public MediationCaseResponseDto openCase(final CreateMediationCaseDto dto) {
        int pillarId = access.requireActivePillar();
        access.requireEnrollment(dto.getEnrollmentId(), pillarId);
        MediationCase mediationCase = caseRepository.saveAndFlush(caseMapper.toNewCase(dto));
        log.info("[VAWG][Mediation] mediation opened from the portal: mediationCaseId={}, enrollmentId={}, caseType={}", mediationCase.getId(), mediationCase.getEnrollmentId(), mediationCase.getCaseType());
        stageEngine.recordActivity(dto.getEnrollmentId(), clock.instant());
        return queryService.toCaseDto(mediationCase);
    }

    /** Corrects an open mediation's case type, mediator or respondent; a closed one → 422. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public MediationCaseResponseDto editCase(final int caseId, final UpdateMediationCaseDto dto) {
        access.requireActivePillar();
        MediationCase mediationCase = queryService.findCase(caseId);
        requireOpen(mediationCase);
        if (dto.caseType() != null) mediationCase.setCaseType(dto.caseType());
        if (dto.mediator() != null) mediationCase.setMediator(trimToNull(dto.mediator()));
        if (dto.respondentName() != null) mediationCase.setRespondentName(trimToNull(dto.respondentName()));
        caseRepository.save(mediationCase);
        log.info("[VAWG][Mediation] mediation edited: mediationCaseId={}", caseId);
        return queryService.toCaseDto(mediationCase);
    }

    /** Closes an open mediation with its outcome and date; 422 when a closing rule fails. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public MediationCaseResponseDto closeCase(final int caseId, final CloseMediationCaseDto dto) {
        access.requireActivePillar();
        MediationCase mediationCase = queryService.findCase(caseId);
        requireOpen(mediationCase);
        String agreementTerms = trimToNull(dto.agreementTerms());
        requireClosingRules(mediationCase, dto, agreementTerms);
        mediationCase.setOutcome(dto.outcome());
        mediationCase.setClosedDate(dto.closedDate());
        mediationCase.setAgreementTerms(agreementTerms);
        caseRepository.save(mediationCase);
        log.info("[VAWG][Mediation] mediation closed: mediationCaseId={}, enrollmentId={}, outcome={}", caseId, mediationCase.getEnrollmentId(), dto.outcome());
        return queryService.toCaseDto(mediationCase);
    }

    /**
     * Closes the mediation as {@code ESCALATED} into a legal case opened on {@code openedDate}, in the case's
     * transaction: it must be open, of the same enrolment, and opened no later than the case.
     */
    public void escalate(final int caseId, final int legalCaseId, final int enrollmentId, final LocalDate openedDate) {
        MediationCase mediationCase = caseRepository.findById(caseId).filter(found -> !found.isDeleted())
                .filter(found -> found.getEnrollmentId() == enrollmentId)
                .orElseThrow(() -> ValidationException.field("escalatedFromMediationCaseId", "Choose a mediation of this survivor."));
        if (!mediationCase.isOpen()) {
            throw ValidationException.field("escalatedFromMediationCaseId", "This mediation is already closed.");
        }
        if (openedDate.isBefore(mediationCase.getOpenedDate())) {
            throw ValidationException.field("openedDate", "A case can't open before the mediation it escalates.");
        }
        mediationCase.setOutcome(MediationCaseOutcome.ESCALATED);
        mediationCase.setClosedDate(openedDate);
        mediationCase.setEscalatedToLegalCaseId(legalCaseId);
        caseRepository.save(mediationCase);
        log.info("[VAWG][Mediation] mediation escalated to a legal case: mediationCaseId={}, legalCaseId={}", caseId, legalCaseId);
    }

    /** The enrolment's open mediation, or a new one opened by the app's first sitting; 422 on {@code caseType} without one. */
    MediationCase findOrOpenForSitting(final int enrollmentId, final CaseType caseType, final LocalDate sessionDate, final String mediator) {
        return caseRepository.findFirstByEnrollmentIdAndOutcomeIsNullAndDeletedFalseOrderByIdDesc(enrollmentId).orElseGet(() -> {
            if (caseType == null) throw ValidationException.field("caseType", "Choose the case type for a new mediation.");
            MediationCase opened = caseRepository.saveAndFlush(caseMapper.toNewCase(enrollmentId, caseType, sessionDate, mediator));
            log.info("[VAWG][Mediation] mediation opened by its first field sitting: mediationCaseId={}, enrollmentId={}, caseType={}", opened.getId(), enrollmentId, caseType);
            return opened;
        });
    }

    /** 422 for a closed mediation: nothing on it can change. */
    static void requireOpen(final MediationCase mediationCase) {
        if (!mediationCase.isOpen()) {
            throw ValidationException.field("mediationCaseId", "This mediation is closed.");
        }
    }

    private static void requireClosingRules(final MediationCase mediationCase, final CloseMediationCaseDto dto, final String agreementTerms) {
        if (dto.outcome() == MediationCaseOutcome.ESCALATED) {
            throw ValidationException.field("outcome", "Open a legal case from the mediation to escalate it.");
        }
        if (dto.closedDate().isBefore(mediationCase.getOpenedDate())) {
            throw ValidationException.field("closedDate", "A mediation can't close before it opened.");
        }
        boolean resolved = dto.outcome() == MediationCaseOutcome.RESOLVED;
        if (resolved && agreementTerms == null) throw ValidationException.field("agreementTerms", "Record the terms agreed.");
        if (!resolved && agreementTerms != null) throw ValidationException.field("agreementTerms", "Only a resolved mediation has agreed terms.");
    }
}

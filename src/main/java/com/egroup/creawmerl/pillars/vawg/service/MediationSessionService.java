package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.FieldDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.dto.CreateMediationSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionResultDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateMediationSessionDto;
import com.egroup.creawmerl.pillars.vawg.mapper.MediationSessionMapper;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationSession;
import com.egroup.creawmerl.pillars.vawg.model.MediationSessionOutcome;
import com.egroup.creawmerl.pillars.vawg.model.ServicePath;
import com.egroup.creawmerl.pillars.vawg.repository.MediationSessionRepository;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import com.egroup.creawmerl.pillars.vawg.service.ServicePathService;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/**
 * Logs, corrects and removes mediation sittings, from the portal and the app's {@code VAWG_MEDIATION_SESSION}
 * form, with the same rules (portal contract, Business rules): the server numbers sittings per mediation
 * (removed ones count), nothing changes on a closed mediation, an adjourned sitting needs its reason and no other
 * has one, the next date isn't before the sitting, and an agreement that needs terms has them.
 * Route permissions apply; each write is one transaction with its audit rows.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MediationSessionService {

    /** The form's {@code document_requirement} code. */
    private static final String MEDIATION_FORM = "VAWG_MEDIATION_SESSION";

    private final MediationSessionRepository sessionRepository;
    private final MediationQueryService queryService;
    private final MediationCaseService caseService;
    private final VawgAccess access;
    private final ServicePathService servicePathService;
    private final StageEngine stageEngine;
    private final DocumentCaptureService documentCaptureService;
    private final MediationSessionMapper sessionMapper;
    private final Clock clock;

    /** Logs a sitting of an open mediation from the portal. */
    @Auditable
    @Transactional
    public MediationSessionResponseDto logSession(final CreateMediationSessionDto dto) {
        access.requireActivePillar();
        MediationCase mediationCase = queryService.findNamedCase(dto.getMediationCaseId());
        MediationCaseService.requireOpen(mediationCase);
        MediationSession session = saveNewSession(sessionMapper.toNewSession(dto, mediationCase.getId(), nextSessionNo(mediationCase)));
        stageEngine.recordActivity(mediationCase.getEnrollmentId(), clock.instant());
        log.info("[VAWG][MediationSession] sitting logged from the portal: sessionId={}, mediationCaseId={}, outcome={}", session.getId(), mediationCase.getId(), session.getOutcome());
        return queryService.toSessionDto(session);
    }

    /**
     * Logs a sitting from the app on the enrolment's open mediation, opening one with this first sitting
     * ({@code caseType} then required). The {@code MEDIATION} path must be open (422 {@code PATH_NOT_ACTIVE}),
     * the mediator is required and the sitting is {@code HELD}. Its documents belong to the mediation. A
     * {@code clientId} already logged returns that sitting and changes nothing.
     */
    @Auditable(payloadIndex = 2)
    @Transactional
    public MediationSessionResultDto logFieldSession(final int enrollmentId, final CaseType caseType, final CreateMediationSessionDto dto,
                                                     final List<FieldDocumentRequestDto> documents, final Instant occurredAt) {
        int pillarId = access.requireActivePillar();
        if (dto.getClientId() == null) throw ValidationException.field("clientId", UserMessages.REQUIRED);
        Optional<MediationSession> earlier = sessionRepository.findByClientId(dto.getClientId().toString());
        if (earlier.isPresent()) {
            log.debug("[VAWG][MediationSession] replayed field sitting, returning the earlier one: sessionId={}", earlier.get().getId());
            return new MediationSessionResultDto(queryService.toSessionDto(requireSameEnrollment(earlier.get(), enrollmentId)), false);
        }
        LiveEnrollmentDto enrollment = access.requireEnrollment(enrollmentId, pillarId);
        servicePathService.requireOpenPath(enrollmentId, ServicePath.MEDIATION);
        if (trimToNull(dto.getMediator()) == null) throw ValidationException.field("mediator", UserMessages.REQUIRED);
        MediationCase mediationCase = caseService.findOrOpenForSitting(enrollmentId, caseType, dto.getSessionDate(), dto.getMediator());
        MediationSession session = sessionMapper.toNewSession(dto, mediationCase.getId(), nextSessionNo(mediationCase));
        session.setOutcome(MediationSessionOutcome.HELD);
        saveNewSession(session);
        attachDocuments(mediationCase, enrollment, documents, pillarId);
        stageEngine.recordActivity(enrollmentId, occurredAt);
        log.info("[VAWG][MediationSession] sitting logged from the field app: sessionId={}, mediationCaseId={}, enrollmentId={}", session.getId(), mediationCase.getId(), enrollmentId);
        return new MediationSessionResultDto(queryService.toSessionDto(session), true);
    }

    /** Corrects a sitting of an open mediation; it never moves to another mediation. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public MediationSessionResponseDto correctSession(final int sessionId, final UpdateMediationSessionDto dto) {
        access.requireActivePillar();
        MediationSession session = queryService.findSession(sessionId);
        MediationCaseService.requireOpen(queryService.findCase(session.getMediationCaseId()));
        sessionMapper.applyCorrection(session, dto);
        requireSittingRules(session);
        sessionRepository.save(session);
        log.info("[VAWG][MediationSession] sitting corrected: sessionId={}, outcome={}", sessionId, session.getOutcome());
        return queryService.toSessionDto(session);
    }

    /** Removes a sitting of an open mediation; its number stays used. */
    @Auditable(payloadIndex = -1)
    @Transactional
    public void removeSession(final int sessionId) {
        access.requireActivePillar();
        MediationSession session = queryService.findSession(sessionId);
        MediationCaseService.requireOpen(queryService.findCase(session.getMediationCaseId()));
        session.setDeleted(true);
        sessionRepository.save(session);
        log.info("[VAWG][MediationSession] sitting removed: sessionId={}, mediationCaseId={}", sessionId, session.getMediationCaseId());
    }

    private MediationSession saveNewSession(final MediationSession session) {
        requireSittingRules(session);
        return sessionRepository.saveAndFlush(session);
    }

    private int nextSessionNo(final MediationCase mediationCase) {
        return sessionRepository.findLastSessionNo(mediationCase.getId()) + 1;
    }

    private void attachDocuments(final MediationCase mediationCase, final LiveEnrollmentDto enrollment, final List<FieldDocumentRequestDto> documents,
                                 final int pillarId) {
        DocumentOwnerDto owner = new DocumentOwnerDto(DocumentOwnerType.MEDIATION_CASE, mediationCase.getId(), enrollment.participantId());
        documentCaptureService.attachFieldDocuments(owner, MEDIATION_FORM, pillarId, documents == null ? List.of() : documents);
    }

    /** A replayed {@code clientId} must be a sitting of the same enrolment's mediation; another's → 422. */
    private MediationSession requireSameEnrollment(final MediationSession earlier, final int enrollmentId) {
        if (queryService.findCase(earlier.getMediationCaseId()).getEnrollmentId() != enrollmentId) {
            throw ValidationException.duplicate("clientId", "This clientId was already used for another record.");
        }
        return earlier;
    }

    /** 422 when the adjournment reason, the next date or the agreement's terms break the sitting rules. */
    private static void requireSittingRules(final MediationSession session) {
        boolean adjourned = session.getOutcome() == MediationSessionOutcome.ADJOURNED;
        if (adjourned && session.getAdjournmentReason() == null) {
            throw ValidationException.field("adjournmentReason", "Say why the sitting was adjourned.");
        }
        if (!adjourned && session.getAdjournmentReason() != null) {
            throw ValidationException.field("adjournmentReason", "Only an adjourned sitting has an adjournment reason.");
        }
        if (session.getNextSessionDate() != null && session.getNextSessionDate().isBefore(session.getSessionDate())) {
            throw ValidationException.field("nextSessionDate", "The next sitting can't be before this one.");
        }
        if (session.getAgreementOutcome() != null && session.getAgreementOutcome().isNeedsTerms() && session.getAgreementTerms() == null) {
            throw ValidationException.field("agreementTerms", "Record the terms agreed.");
        }
    }
}

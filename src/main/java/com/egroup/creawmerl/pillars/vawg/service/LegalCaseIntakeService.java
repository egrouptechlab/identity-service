package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.FieldDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.dto.CreateLegalCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseResultDto;
import com.egroup.creawmerl.pillars.vawg.mapper.LegalCaseMapper;
import com.egroup.creawmerl.pillars.vawg.model.CourtStatus;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCaseOutcome;
import com.egroup.creawmerl.pillars.vawg.model.ServicePath;
import com.egroup.creawmerl.pillars.vawg.repository.LegalCaseRepository;
import com.egroup.creawmerl.pillars.vawg.service.AssigneeChecks;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import com.egroup.creawmerl.pillars.vawg.service.MediationCaseService;
import com.egroup.creawmerl.pillars.vawg.service.ServicePathService;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * Opens legal cases, from the portal and the app's {@code VAWG_LEGAL} form, with the same rules (portal contract,
 * Business rules): a live VAWG enrolment, the court status only ever {@code POLICE_INVESTIGATION} on opening, and
 * an advocate from the advocates list. The portal can open a case from a failed mediation: in the same
 * transaction the mediation closes as {@code ESCALATED} and the case records the attempt. Case creation
 * uses the global {@code WRITE} gate.
 * Route permissions apply; each write is one transaction with its audit rows.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LegalCaseIntakeService {

    /** The form's {@code document_requirement} code. */
    private static final String LEGAL_FORM = "VAWG_LEGAL";
    /** Where CREAW works: the app's time becomes a date there. */
    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");

    private final LegalCaseRepository caseRepository;
    private final LegalQueryService queryService;
    private final MediationCaseService mediationCaseService;
    private final VawgAccess access;
    private final AssigneeChecks assigneeChecks;
    private final ServicePathService servicePathService;
    private final StageEngine stageEngine;
    private final DocumentCaptureService documentCaptureService;
    private final LegalCaseMapper caseMapper;
    private final Clock clock;

    /** Opens a case from the portal, escalating the mediation named in {@code escalatedFromMediationCaseId}. */
    @Auditable
    @Transactional
    public LegalCaseResponseDto openCase(final CreateLegalCaseDto dto) {
        int pillarId = access.requireActivePillar();
        boolean escalating = dto.getEscalatedFromMediationCaseId() != null;
        if (escalating) access.requireActivePillar();
        if (dto.getOpenedDate() == null) throw ValidationException.field("openedDate", UserMessages.REQUIRED);
        access.requireEnrollment(dto.getEnrollmentId(), pillarId);
        LegalCase legalCase = saveNewCase(dto, dto.getOpenedDate(), pillarId);
        if (escalating) escalate(legalCase, dto.getEscalatedFromMediationCaseId());
        stageEngine.recordActivity(dto.getEnrollmentId(), clock.instant());
        log.info("[VAWG][LegalCase] case opened from the portal: legalCaseId={}, enrollmentId={}, caseType={}, escalatedFromMediationCaseId={}", legalCase.getId(), legalCase.getEnrollmentId(), legalCase.getCaseType(), dto.getEscalatedFromMediationCaseId());
        return queryService.toCaseDto(legalCase);
    }

    /**
     * Opens a case from the app, dated the day of {@code occurredAt} and under police investigation. The
     * {@code LEGAL} path must be open (422 {@code PATH_NOT_ACTIVE}); the P3 and PRC forms are required (or
     * deferred) for the case types that need them. A {@code clientId} already used returns that case.
     */
    @Auditable
    @Transactional
    public LegalCaseResultDto openFieldCase(final CreateLegalCaseDto dto, final List<FieldDocumentRequestDto> documents, final Instant occurredAt) {
        int pillarId = access.requireActivePillar();
        if (dto.getClientId() == null) throw ValidationException.field("clientId", UserMessages.REQUIRED);
        Optional<LegalCase> earlier = caseRepository.findByClientId(dto.getClientId().toString());
        if (earlier.isPresent()) {
            log.debug("[VAWG][LegalCase] replayed field case, returning the earlier one: legalCaseId={}", earlier.get().getId());
            return new LegalCaseResultDto(queryService.toCaseDto(requireSameEnrollment(earlier.get(), dto.getEnrollmentId())), false);
        }
        if (dto.getEscalatedFromMediationCaseId() != null) {
            throw ValidationException.field("escalatedFromMediationCaseId", "Escalate a mediation on the portal.");
        }
        LiveEnrollmentDto enrollment = access.requireEnrollment(dto.getEnrollmentId(), pillarId);
        servicePathService.requireOpenPath(dto.getEnrollmentId(), ServicePath.LEGAL);
        LegalCase legalCase = caseMapper.toNewCase(dto, LocalDate.ofInstant(occurredAt, NAIROBI));
        legalCase.setCourtStatus(CourtStatus.POLICE_INVESTIGATION);
        saveNewCase(legalCase, pillarId);
        DocumentOwnerDto owner = new DocumentOwnerDto(DocumentOwnerType.LEGAL_CASE, legalCase.getId(), enrollment.participantId());
        documentCaptureService.attachFieldDocuments(owner, LEGAL_FORM, pillarId, documents == null ? List.of() : documents,
                legalCase.getCaseType().isRequiresP3PrcForms());
        stageEngine.recordActivity(dto.getEnrollmentId(), occurredAt);
        log.info("[VAWG][LegalCase] case opened from the field app: legalCaseId={}, enrollmentId={}, caseType={}", legalCase.getId(), legalCase.getEnrollmentId(), legalCase.getCaseType());
        return new LegalCaseResultDto(queryService.toCaseDto(legalCase), true);
    }

    private LegalCase saveNewCase(final CreateLegalCaseDto dto, final LocalDate openedDate, final int pillarId) {
        if (dto.getCourtStatus() != null && dto.getCourtStatus() != CourtStatus.POLICE_INVESTIGATION) {
            throw ValidationException.field("courtStatus", "A case opens under police investigation; the court sittings set its status.");
        }
        return saveNewCase(caseMapper.toNewCase(dto, openedDate), pillarId);
    }

    private LegalCase saveNewCase(final LegalCase legalCase, final int pillarId) {
        assigneeChecks.requireAssignable("advocateProfessionalId", AssigneeRole.ADVOCATE, pillarId, null, legalCase.getAdvocateProfessionalId());
        return caseRepository.saveAndFlush(legalCase);
    }

    /** Closes the mediation into the new case and records on the case that mediation was tried and failed. */
    private void escalate(final LegalCase legalCase, final int mediationCaseId) {
        mediationCaseService.escalate(mediationCaseId, legalCase.getId(), legalCase.getEnrollmentId(), legalCase.getOpenedDate());
        legalCase.setMediationAttempted(true);
        legalCase.setMediationOutcome(MediationCaseOutcome.UNRESOLVED);
        caseRepository.save(legalCase);
    }

    /** A replayed {@code clientId} must be the same enrolment's case; another's → 422. */
    private static LegalCase requireSameEnrollment(final LegalCase earlier, final int enrollmentId) {
        if (earlier.getEnrollmentId() != enrollmentId) {
            throw ValidationException.duplicate("clientId", "This clientId was already used for another record.");
        }
        return earlier;
    }
}

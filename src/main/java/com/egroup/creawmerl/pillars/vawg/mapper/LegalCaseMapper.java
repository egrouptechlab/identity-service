package com.egroup.creawmerl.pillars.vawg.mapper;

import com.egroup.creawmerl.pillars.vawg.dto.CreateLegalCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseIncludesDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateLegalCaseDto;
import com.egroup.creawmerl.pillars.vawg.model.CaseNumbers;
import com.egroup.creawmerl.pillars.vawg.model.CourtSession;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionOutcome;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import static com.egroup.creawmerl.shared.util.MapUtils.getOrNull;
import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Builds and corrects legal case rows from both channels, and converts them to the case both channels read. */
@Component
public class LegalCaseMapper {

    /** A new case opened on {@code openedDate}, with the court status sent (only ever police investigation, or none). */
    public LegalCase toNewCase(final CreateLegalCaseDto dto, final LocalDate openedDate) {
        LegalCase legalCase = new LegalCase();
        legalCase.setEnrollmentId(dto.getEnrollmentId());
        legalCase.setCaseType(dto.getCaseType());
        legalCase.setOpenedDate(openedDate);
        legalCase.setCourtName(trimToNull(dto.getCourtName()));
        legalCase.setAssignedOfficer(trimToNull(dto.getAssignedOfficer()));
        legalCase.setCourtFileNumber(trimToNull(dto.getCourtFileNumber()));
        legalCase.setObNumber(trimToNull(dto.getObNumber()));
        legalCase.setCounsellor(trimToNull(dto.getCounsellor()));
        legalCase.setOutcomeNotes(trimToNull(dto.getOutcomeNotes()));
        legalCase.setAdvocateProfessionalId(dto.getAdvocateProfessionalId());
        legalCase.setCourtStatus(dto.getCourtStatus());
        legalCase.setClientId(dto.getClientId() == null ? null : dto.getClientId().toString());
        return legalCase;
    }

    /** Applies a correction: {@code null} leaves a field, {@code ""} clears a text. */
    public void applyCorrection(final LegalCase legalCase, final UpdateLegalCaseDto dto) {
        if (dto.getCaseType() != null) legalCase.setCaseType(dto.getCaseType());
        if (dto.getCourtName() != null) legalCase.setCourtName(trimToNull(dto.getCourtName()));
        if (dto.getAssignedOfficer() != null) legalCase.setAssignedOfficer(trimToNull(dto.getAssignedOfficer()));
        if (dto.getCourtFileNumber() != null) legalCase.setCourtFileNumber(trimToNull(dto.getCourtFileNumber()));
        if (dto.getObNumber() != null) legalCase.setObNumber(trimToNull(dto.getObNumber()));
        if (dto.getCounsellor() != null) legalCase.setCounsellor(trimToNull(dto.getCounsellor()));
        if (dto.getOutcomeNotes() != null) legalCase.setOutcomeNotes(trimToNull(dto.getOutcomeNotes()));
        if (dto.getAdvocateProfessionalId() != null) legalCase.setAdvocateProfessionalId(dto.getAdvocateProfessionalId());
    }

    /**
     * The case with its live {@code sessions} counted, the mediation it escalated from ({@code null} when none),
     * and the lists {@code includes} carries.
     */
    public LegalCaseResponseDto toDto(final LegalCase legalCase, final RecordNamesDto names, final List<CourtSession> sessions,
                                      final Integer mediationCaseId, final LegalCaseIncludesDto includes) {
        return LegalCaseResponseDto.builder()
                .id(legalCase.getId())
                .createdAt(legalCase.getCreatedAt())
                .updatedAt(legalCase.getUpdatedAt())
                .status(legalCase.getStatus())
                .caseNumber(CaseNumbers.legalCase(legalCase.getId()))
                .enrollmentId(legalCase.getEnrollmentId())
                .participantId(names.participantOf(legalCase.getEnrollmentId()))
                .participantName(names.participantNameOf(legalCase.getEnrollmentId()))
                .caseType(legalCase.getCaseType())
                .caseTypeRoute(legalCase.getCaseType().getDefaultRoute())
                .caseTypeRequiresForms(legalCase.getCaseType().isRequiresP3PrcForms())
                .courtName(legalCase.getCourtName())
                .assignedOfficer(legalCase.getAssignedOfficer())
                .nextCourtDate(legalCase.getNextCourtDate())
                .courtFileNumber(legalCase.getCourtFileNumber())
                .obNumber(legalCase.getObNumber())
                .counsellor(legalCase.getCounsellor())
                .mediationAttempted(legalCase.isMediationAttempted())
                .mediationOutcome(legalCase.getMediationOutcome())
                .courtStatus(legalCase.getCourtStatus())
                .rulingDate(legalCase.getRulingDate())
                .outcomeNotes(legalCase.getOutcomeNotes())
                .advocateProfessionalId(legalCase.getAdvocateProfessionalId())
                .advocateName(getOrNull(names.getProfessionalNames(), legalCase.getAdvocateProfessionalId()))
                .openedDate(legalCase.getOpenedDate())
                .closedDate(legalCase.getClosedDate())
                .clientId(legalCase.getClientId())
                .courtSessionCount(sessions.size())
                .adjournmentCount((int) sessions.stream().filter(session -> session.getOutcome() == CourtSessionOutcome.ADJOURNED).count())
                .lastSessionDate(sessions.stream().map(CourtSession::getSessionDate).max(Comparator.naturalOrder()).orElse(null))
                .mediationCaseId(mediationCaseId)
                .mediationCaseNumber(CaseNumbers.mediationCase(mediationCaseId))
                .documents(includes.getDocuments())
                .counselling(includes.getCounselling())
                .courtSessions(includes.getCourtSessions())
                .mediation(includes.getMediation())
                .build();
    }
}

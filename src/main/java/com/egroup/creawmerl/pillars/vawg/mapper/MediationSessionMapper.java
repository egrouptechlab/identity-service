package com.egroup.creawmerl.pillars.vawg.mapper;

import com.egroup.creawmerl.pillars.vawg.dto.CreateMediationSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateMediationSessionDto;
import com.egroup.creawmerl.pillars.vawg.model.CaseNumbers;
import com.egroup.creawmerl.pillars.vawg.model.MediationSession;
import org.springframework.stereotype.Component;

import java.util.List;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Builds and corrects mediation sitting rows from both channels, and converts them to the sitting both channels read. */
@Component
public class MediationSessionMapper {

    /** A new sitting of the mediation with the number the server decided. */
    public MediationSession toNewSession(final CreateMediationSessionDto dto, final int mediationCaseId, final int sessionNo) {
        MediationSession session = new MediationSession();
        session.setMediationCaseId(mediationCaseId);
        session.setSessionNo(sessionNo);
        session.setSessionDate(dto.getSessionDate());
        session.setOutcome(dto.getOutcome());
        session.setAdjournmentReason(trimToNull(dto.getAdjournmentReason()));
        session.setNextSessionDate(dto.getNextSessionDate());
        session.setVenue(trimToNull(dto.getVenue()));
        session.setMediator(trimToNull(dto.getMediator()));
        session.setAttendedBy(trimToNull(dto.getAttendedBy()));
        session.setRespondentPresent(dto.getRespondentPresent());
        session.setNotes(trimToNull(dto.getNotes()));
        session.setPartiesPresent(distinct(dto.getPartiesPresent()));
        session.setAgreementOutcome(dto.getAgreementOutcome());
        session.setAgreementTerms(trimToNull(dto.getAgreementTerms()));
        session.setClientId(dto.getClientId() == null ? null : dto.getClientId().toString());
        return session;
    }

    /** Applies a correction: {@code null} leaves a field, {@code ""} clears a text. */
    public void applyCorrection(final MediationSession session, final UpdateMediationSessionDto dto) {
        if (dto.getSessionDate() != null) session.setSessionDate(dto.getSessionDate());
        if (dto.getOutcome() != null) session.setOutcome(dto.getOutcome());
        if (dto.getAdjournmentReason() != null) session.setAdjournmentReason(trimToNull(dto.getAdjournmentReason()));
        if (dto.getNextSessionDate() != null) session.setNextSessionDate(dto.getNextSessionDate());
        if (dto.getVenue() != null) session.setVenue(trimToNull(dto.getVenue()));
        if (dto.getMediator() != null) session.setMediator(trimToNull(dto.getMediator()));
        if (dto.getAttendedBy() != null) session.setAttendedBy(trimToNull(dto.getAttendedBy()));
        if (dto.getRespondentPresent() != null) session.setRespondentPresent(dto.getRespondentPresent());
        if (dto.getNotes() != null) session.setNotes(trimToNull(dto.getNotes()));
        if (dto.getPartiesPresent() != null) session.setPartiesPresent(distinct(dto.getPartiesPresent()));
        if (dto.getAgreementOutcome() != null) session.setAgreementOutcome(dto.getAgreementOutcome());
        if (dto.getAgreementTerms() != null) session.setAgreementTerms(trimToNull(dto.getAgreementTerms()));
    }

    /** The sitting with its mediation's enrolment, case number and survivor. */
    public MediationSessionResponseDto toDto(final MediationSession session, final Integer enrollmentId, final RecordNamesDto names) {
        return MediationSessionResponseDto.builder()
                .id(session.getId())
                .createdAt(session.getCreatedAt())
                .updatedAt(session.getUpdatedAt())
                .status(session.getStatus())
                .mediationCaseId(session.getMediationCaseId())
                .caseNumber(CaseNumbers.mediationCase(session.getMediationCaseId()))
                .enrollmentId(enrollmentId)
                .participantId(names.participantOf(enrollmentId))
                .participantName(names.participantNameOf(enrollmentId))
                .sessionNo(session.getSessionNo())
                .sessionDate(session.getSessionDate())
                .outcome(session.getOutcome())
                .adjournmentReason(session.getAdjournmentReason())
                .nextSessionDate(session.getNextSessionDate())
                .venue(session.getVenue())
                .mediator(session.getMediator())
                .attendedBy(session.getAttendedBy())
                .respondentPresent(session.getRespondentPresent())
                .notes(session.getNotes())
                .partiesPresent(session.getPartiesPresent())
                .agreementOutcome(session.getAgreementOutcome())
                .agreementTerms(session.getAgreementTerms())
                .clientId(session.getClientId())
                .build();
    }

    private static <T> List<T> distinct(final List<T> values) {
        return values == null ? null : values.stream().distinct().toList();
    }
}

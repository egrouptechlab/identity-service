package com.egroup.creawmerl.pillars.vawg.mapper;

import com.egroup.creawmerl.pillars.vawg.dto.CourtSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateCourtSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateCourtSessionDto;
import com.egroup.creawmerl.pillars.vawg.model.CaseNumbers;
import com.egroup.creawmerl.pillars.vawg.model.CourtSession;
import org.springframework.stereotype.Component;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Builds and corrects court sitting rows, and converts them to the sitting that is read. */
@Component
public class CourtSessionMapper {

    /** A new sitting of the case with the number the server decided. */
    public CourtSession toNewSession(final CreateCourtSessionDto dto, final int sessionNo) {
        CourtSession session = new CourtSession();
        session.setLegalCaseId(dto.getLegalCaseId());
        session.setSessionNo(sessionNo);
        session.setSessionType(dto.getSessionType());
        session.setSessionDate(dto.getSessionDate());
        session.setOutcome(dto.getOutcome());
        session.setAdjournmentReason(trimToNull(dto.getAdjournmentReason()));
        session.setNextSessionDate(dto.getNextSessionDate());
        session.setCourtName(trimToNull(dto.getCourtName()));
        session.setPresidingOfficer(trimToNull(dto.getPresidingOfficer()));
        session.setAttendedBy(trimToNull(dto.getAttendedBy()));
        session.setAccusedPresent(dto.getAccusedPresent());
        session.setNotes(trimToNull(dto.getNotes()));
        return session;
    }

    /** Applies a correction: {@code null} leaves a field, {@code ""} clears a text. */
    public void applyCorrection(final CourtSession session, final UpdateCourtSessionDto dto) {
        if (dto.getSessionType() != null) session.setSessionType(dto.getSessionType());
        if (dto.getSessionDate() != null) session.setSessionDate(dto.getSessionDate());
        if (dto.getOutcome() != null) session.setOutcome(dto.getOutcome());
        if (dto.getAdjournmentReason() != null) session.setAdjournmentReason(trimToNull(dto.getAdjournmentReason()));
        if (dto.getNextSessionDate() != null) session.setNextSessionDate(dto.getNextSessionDate());
        if (dto.getCourtName() != null) session.setCourtName(trimToNull(dto.getCourtName()));
        if (dto.getPresidingOfficer() != null) session.setPresidingOfficer(trimToNull(dto.getPresidingOfficer()));
        if (dto.getAttendedBy() != null) session.setAttendedBy(trimToNull(dto.getAttendedBy()));
        if (dto.getAccusedPresent() != null) session.setAccusedPresent(dto.getAccusedPresent());
        if (dto.getNotes() != null) session.setNotes(trimToNull(dto.getNotes()));
    }

    /** The sitting with its case's enrolment, number and survivor. */
    public CourtSessionResponseDto toDto(final CourtSession session, final Integer enrollmentId, final RecordNamesDto names) {
        return CourtSessionResponseDto.builder()
                .id(session.getId())
                .createdAt(session.getCreatedAt())
                .updatedAt(session.getUpdatedAt())
                .status(session.getStatus())
                .legalCaseId(session.getLegalCaseId())
                .caseNumber(CaseNumbers.legalCase(session.getLegalCaseId()))
                .enrollmentId(enrollmentId)
                .participantId(names.participantOf(enrollmentId))
                .participantName(names.participantNameOf(enrollmentId))
                .sessionNo(session.getSessionNo())
                .sessionType(session.getSessionType())
                .sessionDate(session.getSessionDate())
                .outcome(session.getOutcome())
                .adjournmentReason(session.getAdjournmentReason())
                .nextSessionDate(session.getNextSessionDate())
                .courtName(session.getCourtName())
                .presidingOfficer(session.getPresidingOfficer())
                .attendedBy(session.getAttendedBy())
                .accusedPresent(session.getAccusedPresent())
                .notes(session.getNotes())
                .build();
    }
}

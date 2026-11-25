package com.egroup.creawmerl.pillars.vawg.mapper;

import com.egroup.creawmerl.pillars.vawg.dto.CounsellingSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateCounsellingSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSession;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSessionType;
import org.springframework.stereotype.Component;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Builds counselling session rows from both channels and converts them to the one session both channels read. */
@Component
public class CounsellingSessionMapper {

    /** A new session with the number and type the server decided. */
    public CounsellingSession toNewSession(final CreateCounsellingSessionDto dto, final int sessionNo, final CounsellingSessionType sessionType) {
        CounsellingSession session = new CounsellingSession();
        session.setEnrollmentId(dto.getEnrollmentId());
        session.setSessionNo(sessionNo);
        session.setSessionDate(dto.getSessionDate());
        session.setSessionType(sessionType);
        session.setCounsellorUserId(dto.getCounsellorUserId());
        session.setCounsellorProfessionalId(dto.getCounsellorProfessionalId());
        session.setCounsellorName(trimToNull(dto.getCounsellorName()));
        session.setNotes(trimToNull(dto.getNotes()));
        session.setClientId(dto.getClientId() == null ? null : dto.getClientId().toString());
        return session;
    }

    public CounsellingSessionResponseDto toDto(final CounsellingSession session, final RecordNamesDto names) {
        return CounsellingSessionResponseDto.builder()
                .id(session.getId())
                .createdAt(session.getCreatedAt())
                .updatedAt(session.getUpdatedAt())
                .status(session.getStatus())
                .enrollmentId(session.getEnrollmentId())
                .participantId(names.participantOf(session.getEnrollmentId()))
                .participantName(names.participantNameOf(session.getEnrollmentId()))
                .sessionNo(session.getSessionNo())
                .sessionDate(session.getSessionDate())
                .sessionType(session.getSessionType())
                .counsellorUserId(session.getCounsellorUserId())
                .counsellorProfessionalId(session.getCounsellorProfessionalId())
                .counsellorName(names.personName(session.getCounsellorUserId(), session.getCounsellorProfessionalId(), session.getCounsellorName()))
                .counsellorKind(RecordNamesDto.personKind(session.getCounsellorUserId(), session.getCounsellorProfessionalId()))
                .notes(session.getNotes())
                .clientId(session.getClientId())
                .build();
    }
}

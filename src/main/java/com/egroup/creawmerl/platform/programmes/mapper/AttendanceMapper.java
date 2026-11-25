package com.egroup.creawmerl.platform.programmes.mapper;

import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.model.ActivityAttendance;
import org.springframework.stereotype.Component;

@Component
public class AttendanceMapper {
    public ActivityAttendance toNewAttendance(final int sessionId, final CreateAttendanceDto dto) {
        var row = new ActivityAttendance();
        row.setSessionId(sessionId);
        row.setParticipantId(dto.getParticipantId());
        row.setGroupMemberId(dto.getGroupMemberId());
        row.setAttendeeName(dto.getAttendeeName() == null ? null : dto.getAttendeeName().trim());
        return row;
    }

    public AttendanceResponseDto toDto(final ActivityAttendance row) {
        return AttendanceResponseDto.builder().id(row.getId()).sessionId(row.getSessionId())
                .participantId(row.getParticipantId()).groupMemberId(row.getGroupMemberId())
                .attendeeName(row.getAttendeeName()).deleted(row.isDeleted()).build();
    }
}

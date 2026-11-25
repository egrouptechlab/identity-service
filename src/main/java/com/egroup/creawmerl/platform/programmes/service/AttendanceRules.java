package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.programmes.dto.CreateAttendanceDto;
import com.egroup.creawmerl.platform.programmes.model.ActivitySession;
import com.egroup.creawmerl.platform.programmes.repository.*;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AttendanceRules {
    private final ParticipantDirectoryService participants;
    private final LiveEnrollmentService enrollments;
    private final ProgrammeGroupMemberRepository members;
    private final ActivityAttendanceRepository attendance;

    public void requireActiveSession(final ActivitySession session) {
        if (!session.isActive()) throw ValidationException.field("session_id", "Attendance requires an active session.");
    }

    public void requireAttendee(final ActivitySession session, final CreateAttendanceDto dto) {
        if (dto.getParticipantId() != null) {
            int participantId = dto.getParticipantId();
            if (!participants.isActiveParticipant(participantId)
                    || enrollments.findLiveEnrollment(participantId, session.getPillarId()).isEmpty()
                    || (session.getEnrollmentId() != null && enrollments.findLiveEnrollment(session.getEnrollmentId())
                    .filter(x -> Objects.equals(x.participantId(), participantId)).isEmpty())) {
                throw ValidationException.field("participant_id", "Choose an active participant enrolled in this session's pillar.");
            }
            if (attendance.existsBySessionAndRegisteredParticipant(session.getId(), participantId)) {
                throw ValidationException.duplicate("participant_id", "This participant already has attendance history for this session.");
            }
        } else if (dto.getGroupMemberId() != null) {
            var member = members.findById(dto.getGroupMemberId())
                    .filter(x -> x.isActive() && x.getLeftOn() == null && Objects.equals(x.getGroupId(), session.getGroupId()))
                    .orElseThrow(() -> ValidationException.field("group_member_id", "Choose a current member of this session's group."));
            if (attendance.existsBySessionIdAndGroupMemberId(session.getId(), dto.getGroupMemberId())
                    || (member.getParticipantId() != null
                    && attendance.existsBySessionAndRegisteredParticipant(session.getId(), member.getParticipantId()))) {
                throw ValidationException.duplicate("group_member_id", "This member already has attendance history for this session.");
            }
        } else if (attendance.existsBySessionIdAndAttendeeNameIgnoreCase(session.getId(), dto.getAttendeeName().trim())) {
            throw ValidationException.duplicate("attendee_name", "This name already has attendance history for this session.");
        }
    }
}

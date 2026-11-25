package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.AttendanceMapper;
import com.egroup.creawmerl.platform.programmes.mapper.GroupActivityMapper;
import com.egroup.creawmerl.platform.programmes.model.*;
import com.egroup.creawmerl.platform.programmes.repository.*;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class GroupAttendanceCaptureService {
    private final ProgrammeAccess access;
    private final ActivitySessionRepository sessions;
    private final ActivityAttendanceRepository attendance;
    private final ProgrammeGroupRepository groups;
    private final GroupActivityRules groupRules;
    private final AttendanceRules attendanceRules;
    private final AttendanceMapper attendanceMapper;
    private final GroupActivityMapper mapper;
    private final GroupActivityQueryService queries;
    private final DocumentCaptureService documents;

    @Transactional
    @Auditable(payloadIndex = 1)
    public GroupActivityResultDto<GroupAttendanceAnswersDto> captureAttendance(final int groupId, final GroupAttendanceRequestDto dto) {
        var group = access.group(groupId, PermissionCode.RECORD_WRITE, true);
        var session = sessions.findLockedById(dto.getSessionId())
                .filter(x -> Objects.equals(x.getGroupId(), groupId) && Objects.equals(x.getPillarId(), group.getPillarId()))
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        String clientId = dto.getClientId().toString();
        var replay = attendance.findBySourceClientIdOrderById(clientId);
        if (!replay.isEmpty()) {
            log.debug("[PROGRAMME][GroupAttendance] replayed field attendance sheet, returning the earlier one: sessionId={}", session.getId());
            if (replay.stream().anyMatch(x -> !Objects.equals(x.getSessionId(), session.getId()))) {
                throw ValidationException.duplicate("clientId", "This identifier belongs to another attendance sheet.");
            }
            return mapper.toResult(queries.attendanceRecord(session, replay), false);
        }
        if (sessions.findByClientId(clientId).isPresent()) {
            throw ValidationException.duplicate("clientId", "This identifier already belongs to a session.");
        }
        groupRules.requireApproved(group);
        attendanceRules.requireActiveSession(session);
        boolean wee = "WEE".equals(access.pillarCode(group.getPillarId()));
        List<ActivityAttendance> rows = new ArrayList<>();
        var sheet = dto.getAnswers().getMembers();
        for (int id : sheet.getPresentMemberIds() == null ? List.<Integer>of() : sheet.getPresentMemberIds()) {
            var attendee = wee ? CreateAttendanceDto.builder().groupMemberId(id).build()
                    : CreateAttendanceDto.builder().participantId(id).build();
            attendanceRules.requireAttendee(session, attendee);
            rows.add(attendanceMapper.toNewAttendance(session.getId(), attendee));
        }
        for (String name : sheet.getAddedNames() == null ? List.<String>of() : sheet.getAddedNames()) {
            var attendee = CreateAttendanceDto.builder().attendeeName(name).build();
            attendanceRules.requireAttendee(session, attendee);
            rows.add(attendanceMapper.toNewAttendance(session.getId(), attendee));
        }
        rows.forEach(row -> row.setSourceClientId(clientId));
        attendance.saveAllAndFlush(rows);
        log.info("[PROGRAMME][GroupAttendance] attendance sheet captured: groupId={}, sessionId={}, attendees={}", groupId, session.getId(), rows.size());
        documents.attachFieldDocuments(new DocumentOwnerDto(DocumentOwnerType.ACTIVITY_ATTENDANCE, rows.getFirst().getId(), null),
                "GROUP_ATTENDANCE", group.getPillarId(), dto.getDocuments() == null ? List.of() : dto.getDocuments());
        groupRules.recordActivity(group, dto.getOccurredAt());
        groups.saveAndFlush(group);
        return mapper.toResult(queries.attendanceRecord(session, rows), true);
    }
}

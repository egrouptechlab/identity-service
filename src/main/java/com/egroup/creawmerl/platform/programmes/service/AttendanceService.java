package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.AttendanceMapper;
import com.egroup.creawmerl.platform.programmes.repository.ActivityAttendanceRepository;
import com.egroup.creawmerl.shared.dto.*;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AttendanceService {
    private final ActivitySessionAccess access;
    private final ActivityAttendanceRepository attendance;
    private final AttendanceRules rules;
    private final AttendanceMapper mapper;

    @Transactional(readOnly = true)
    public PaginatedResponseDto<AttendanceResponseDto> listAttendance(final String pillar, final int sessionId,
                                                                     final boolean includeDeleted, final FiltersDto filters) {
        access.require(pillar, sessionId, PermissionCode.RECORD_READ, false);
        return PaginatedResponseDto.from(attendance.findWithFilters(sessionId, includeDeleted, filters.toPageable()), mapper::toDto);
    }

    @Transactional
    @Auditable(payloadIndex = 2)
    public AttendanceResponseDto addAttendance(final String pillar, final int sessionId, final CreateAttendanceDto dto) {
        var session = access.require(pillar, sessionId, PermissionCode.RECORD_WRITE, true);
        rules.requireActiveSession(session);
        rules.requireAttendee(session, dto);
        var row = mapper.toNewAttendance(sessionId, dto);
        attendance.saveAndFlush(row);
        log.info("[PROGRAMME][Attendance] attendance added: attendanceId={}, sessionId={}", row.getId(), sessionId);
        return mapper.toDto(row);
    }

    @Transactional
    @Auditable(payloadIndex = -1)
    public AttendanceResponseDto deleteAttendance(final String pillar, final int sessionId, final int attendanceId) {
        return setDeleted(pillar, sessionId, attendanceId, true);
    }

    @Transactional
    @Auditable(payloadIndex = -1)
    public AttendanceResponseDto restoreAttendance(final String pillar, final int sessionId, final int attendanceId) {
        return setDeleted(pillar, sessionId, attendanceId, false);
    }

    private AttendanceResponseDto setDeleted(final String pillar, final int sessionId, final int attendanceId, final boolean deleted) {
        var session = access.require(pillar, sessionId, PermissionCode.RECORD_DELETE, true);
        if (!deleted) rules.requireActiveSession(session);
        var row = attendance.findById(attendanceId).filter(x -> x.getSessionId() == sessionId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        row.setDeleted(deleted);
        attendance.saveAndFlush(row);
        log.info("[PROGRAMME][Attendance] attendance {}: attendanceId={}, sessionId={}", deleted ? "deleted" : "restored", attendanceId, sessionId);
        return mapper.toDto(row);
    }
}

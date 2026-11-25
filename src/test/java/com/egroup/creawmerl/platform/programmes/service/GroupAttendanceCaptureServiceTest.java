package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.*;
import com.egroup.creawmerl.platform.programmes.model.*;
import com.egroup.creawmerl.platform.programmes.repository.*;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.shared.security.PermissionCode;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GroupAttendanceCaptureServiceTest {
    @Mock ProgrammeAccess access;
    @Mock ActivitySessionRepository sessions;
    @Mock ActivityAttendanceRepository attendance;
    @Mock ProgrammeGroupRepository groups;
    @Mock AttendanceRules attendanceRules;
    @Mock GroupActivityQueryService queries;
    @Mock DocumentCaptureService documents;
    private GroupAttendanceCaptureService service;
    private ProgrammeGroup group;
    private ActivitySession session;
    private final UUID clientId = UUID.randomUUID();
    private final Instant occurredAt = Instant.parse("2026-10-29T10:00:00Z");

    @BeforeEach
    void setUp() {
        service = new GroupAttendanceCaptureService(access, sessions, attendance, groups, new GroupActivityRules(access),
                attendanceRules, new AttendanceMapper(), new GroupActivityMapper(), queries, documents);
        group = new ProgrammeGroup();
        group.setId(3);
        group.setPillarId(2);
        group.setApprovalStatus(GroupApprovalStatus.APPROVED);
        session = new ActivitySession();
        session.setId(8);
        session.setGroupId(3);
        session.setPillarId(2);
        when(access.group(3, PermissionCode.RECORD_WRITE, true)).thenReturn(group);
        when(sessions.findLockedById(8)).thenReturn(Optional.of(session));
    }

    @Test
    void weeSheetUsesMemberIdsSharedReceiptAndFirstRowDocumentOwner() {
        when(access.pillarCode(2)).thenReturn("WEE");
        when(attendance.saveAllAndFlush(anyList())).thenAnswer(call -> {
            List<ActivityAttendance> rows = call.getArgument(0);
            for (int i = 0; i < rows.size(); i++) rows.get(i).setId(40 + i);
            return rows;
        });
        assertThat(service.captureAttendance(3, request()).isCreated()).isTrue();
        verify(attendanceRules).requireAttendee(eq(session), argThat(x -> Objects.equals(x.getGroupMemberId(), 12)));
        verify(attendance).saveAllAndFlush(argThat(rows -> {
            var iterator = rows.iterator();
            var first = iterator.next();
            var second = iterator.next();
            return !iterator.hasNext() && first.getGroupMemberId() == 12 && second.getAttendeeName().equals("Jane")
                    && clientId.toString().equals(first.getSourceClientId()) && clientId.toString().equals(second.getSourceClientId());
        }));
        verify(documents).attachFieldDocuments(new DocumentOwnerDto(DocumentOwnerType.ACTIVITY_ATTENDANCE, 40, null),
                "GROUP_ATTENDANCE", 2, List.of());
        assertThat(group.getLastActivityAt()).isEqualTo(occurredAt);
    }

    @Test
    void srhrSheetUsesParticipantIdsNotGroupMemberIds() {
        when(access.pillarCode(2)).thenReturn("SRHR");
        when(attendance.saveAllAndFlush(anyList())).thenAnswer(call -> {
            List<ActivityAttendance> rows = call.getArgument(0);
            rows.getFirst().setId(40);
            return rows;
        });
        service.captureAttendance(3, request());
        verify(attendanceRules).requireAttendee(eq(session), argThat(x -> Objects.equals(x.getParticipantId(), 12)
                && x.getGroupMemberId() == null));
    }

    @Test
    void replayReturnsOriginalWithoutEligibilityChecksOrNewDocuments() {
        var row = new ActivityAttendance();
        row.setSessionId(8);
        when(attendance.findBySourceClientIdOrderById(clientId.toString())).thenReturn(List.of(row));
        var stored = GroupActivityRecordDto.<GroupAttendanceAnswersDto>builder().id(8).build();
        when(queries.attendanceRecord(session, List.of(row))).thenReturn(stored);
        var result = service.captureAttendance(3, request());
        assertThat(result.isCreated()).isFalse();
        assertThat(result.getRecord()).isSameAs(stored);
        verifyNoInteractions(attendanceRules, documents, groups);
        verify(attendance, never()).saveAllAndFlush(any());
    }

    @Test
    void replayCannotChangeSession() {
        var row = new ActivityAttendance();
        row.setSessionId(99);
        when(attendance.findBySourceClientIdOrderById(clientId.toString())).thenReturn(List.of(row));
        assertThatThrownBy(() -> service.captureAttendance(3, request())).isInstanceOf(ValidationException.class);
        verifyNoInteractions(documents);
    }

    @Test
    void sessionMustBelongToGroupAndPillar() {
        session.setGroupId(99);
        assertThatThrownBy(() -> service.captureAttendance(3, request())).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(attendance, documents);
    }

    @Test
    void rejectsUnapprovedGroupsBeforeWritingAttendance() {
        group.setApprovalStatus(GroupApprovalStatus.PENDING);
        assertThatThrownBy(() -> service.captureAttendance(3, request()))
                .isInstanceOfSatisfying(ValidationException.class, error ->
                        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.GROUP_NOT_APPROVED));
        verify(attendance, never()).saveAllAndFlush(any());
    }

    private GroupAttendanceRequestDto request() {
        return GroupAttendanceRequestDto.builder().clientId(clientId).sessionId(8).occurredAt(occurredAt)
                .answers(GroupAttendanceAnswersDto.builder().members(AttendanceMembersDto.builder()
                        .presentMemberIds(List.of(12)).addedNames(List.of(" Jane ")).totalMembers(500).build()).build()).build();
    }
}

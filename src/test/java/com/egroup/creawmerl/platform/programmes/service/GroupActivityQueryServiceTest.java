package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.platform.documents.dto.*;
import com.egroup.creawmerl.platform.documents.model.*;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.people.service.professional.PartnerProfessionalQueryService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.GroupActivityMapper;
import com.egroup.creawmerl.platform.programmes.model.*;
import com.egroup.creawmerl.platform.programmes.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import com.egroup.creawmerl.shared.security.PermissionCode;
import static org.mockito.ArgumentMatchers.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GroupActivityQueryServiceTest {
    @Mock ProgrammeAccess access;
    @Mock ActivitySessionRepository sessions;
    @Mock ActivityAttendanceRepository attendance;
    @Mock ProgrammeGroupMemberRepository members;
    @Mock ActivityTypeRepository types;
    @Mock ActivityTopicRepository topics;
    @Mock UserDirectoryService users;
    @Mock PartnerProfessionalQueryService professionals;
    @Mock DocumentQueryService documents;
    @Mock AuditLogService audit;
    private GroupActivityQueryService service;
    private final Instant created = Instant.parse("2026-10-30T10:00:00Z");

    @BeforeEach
    void setUp() {
        service = new GroupActivityQueryService(access, sessions, attendance, members, types, topics,
                users, professionals, documents, audit, new GroupActivityMapper());
    }

    @Test
    void weeReadReconstructsStoredAnswersAndServerTimeNotNewRequestValues() {
        var row = new ActivitySession();
        row.setId(8);
        row.setPillarId(2);
        row.setGroupId(3);
        row.setClientId("client");
        row.setCreatedAt(created);
        row.setSessionDate(LocalDate.parse("2026-10-28"));
        row.setTrainingModuleCode("BUSINESS_SKILLS");
        row.setTrainingTopicCode("PRICING_PROFIT");
        row.setNotes("Facilitator: Jane");
        when(audit.findCreationLogs(ActivitySession.TABLE, List.of(8))).thenReturn(Map.of(8, AuditLogResponseDto.builder()
                .performedBy(7).performedByName("Staff").build()));
        var record = service.weeRecord(row);
        assertThat(record.getAnswers().getTrainer().getName()).isEqualTo("Jane");
        assertThat(record.getAnswers().getTopic()).isEqualTo("PRICING_PROFIT");
        assertThat(record.getOccurredAt()).isEqualTo(created);
        assertThat(record.getRecordedBy().userId()).isEqualTo(7);
        assertThat(record.getCreatedAt()).isEqualTo(created);
    }

    @Test
    void sheetReadRebuildsActiveAttendeesAndCurrentCountButKeepsOriginalDocumentOwner() {
        var session = new ActivitySession();
        session.setId(8);
        session.setGroupId(3);
        session.setPillarId(2);
        var first = new ActivityAttendance();
        first.setId(40);
        first.setSourceClientId("sheet");
        first.setGroupMemberId(12);
        first.setDeleted(true);
        first.setCreatedAt(created);
        var next = new ActivityAttendance();
        next.setId(41);
        next.setAttendeeName("Jane");
        when(members.countCurrentMembers(3)).thenReturn(14L);
        when(audit.findCreationLogs(ActivityAttendance.TABLE, List.of(40))).thenReturn(Map.of(40, AuditLogResponseDto.builder().performedBy(7).build()));
        var owner = new DocumentOwnerDto(DocumentOwnerType.ACTIVITY_ATTENDANCE, 40, null);
        when(documents.listDocuments(owner, 2)).thenReturn(List.of(DocumentResponseDto.builder().id(88)
                .documentType("ATTENDANCE_SHEET").pageCount(1).deferred(true).verificationStatus(VerificationStatus.PENDING_UPLOAD).build()));
        var record = service.attendanceRecord(session, List.of(first, next));
        assertThat(record.getId()).isEqualTo(8);
        assertThat(record.getAnswers().getMembers().getPresentMemberIds()).isEmpty();
        assertThat(record.getAnswers().getMembers().getAddedNames()).containsExactly("Jane");
        assertThat(record.getAnswers().getMembers().getTotalMembers()).isEqualTo(14);
        assertThat(record.getDocuments().getFirst().getStatus()).isEqualTo("PENDING_UPLOAD");
        assertThat(record.getOccurredAt()).isEqualTo(created);
    }

    @Test
    void recordListPagesDatabaseReceiptsBeforeLoadingAnswersAndDocuments() {
        var index = mock(GroupActivityRecordIndex.class);
        when(index.getSessionId()).thenReturn(8);
        when(index.getFormCode()).thenReturn("WEE_TRAINING_SESSION");
        var row = new ActivitySession();
        row.setId(8);
        row.setPillarId(2);
        row.setClientId("client");
        row.setCreatedAt(created);
        var filters = new GroupActivityFiltersDto();
        filters.setPage(2);
        filters.setPageSize(1);
        filters.setFormCode("WEE_TRAINING_SESSION");
        var pageable = PageRequest.of(1, 1);
        when(sessions.findGroupRecords(3, "WEE_TRAINING_SESSION", pageable))
                .thenReturn(new PageImpl<>(List.of(index), pageable, 2));
        when(sessions.findById(8)).thenReturn(Optional.of(row));
        when(audit.findCreationLogs(ActivitySession.TABLE, List.of(8))).thenReturn(Map.of(8, AuditLogResponseDto.builder().performedBy(7).build()));
        var result = service.listRecords(3, filters);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.totalItems()).isEqualTo(2);
        assertThat(result.items()).hasSize(1);
        verify(access).group(3, PermissionCode.RECORD_READ, false);
        verify(documents, times(1)).listDocuments(any(), eq(2));
    }

    @Test
    void seededRowWithNoAuditEntryIsListedWithNoRecorder() {
        var row = new ActivitySession();
        row.setId(8);
        row.setPillarId(2);
        row.setCreatedAt(created);
        when(audit.findCreationLogs(ActivitySession.TABLE, List.of(8))).thenReturn(Map.of());
        var record = service.weeRecord(row);
        assertThat(record.getRecordedBy()).isNull();
    }
}

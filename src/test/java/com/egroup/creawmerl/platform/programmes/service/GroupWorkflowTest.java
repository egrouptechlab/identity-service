package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.ProgrammeGroupMapper;
import com.egroup.creawmerl.platform.programmes.model.*;
import com.egroup.creawmerl.platform.programmes.repository.*;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.shared.security.PermissionCode;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GroupWorkflowTest {
    @Mock ProgrammeAccess access;
    @Mock ProgrammeGroupRepository groups;
    @Mock ProgrammeGroupMemberRepository members;
    @Mock ParticipantDirectoryService participants;
    @Mock LocationService locations;
    @Mock ProgrammeOptions options;
    @Mock GroupQueryService queries;
    private final ProgrammeGroupMapper mapper = new ProgrammeGroupMapper();
    private final Instant now = Instant.parse("2026-10-30T10:00:00Z");
    private ProgrammeGroup group;
    private GroupIntakeService intake;
    private GroupApprovalService approvals;
    private GroupMemberService membership;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(7, null, List.of()));
        group = new ProgrammeGroup();
        group.setId(3);
        group.setPillarId(2);
        group.setSubmittedBy(9);
        intake = new GroupIntakeService(access, groups, members, participants, locations, options, mapper, queries);
        approvals = new GroupApprovalService(access, groups, queries, Clock.fixed(now, ZoneOffset.UTC));
        membership = new GroupMemberService(access, members, participants, mapper);
    }

    @AfterEach
    void clearContext() { SecurityContextHolder.clearContext(); }

    @Test
    void createsPendingGroupWithDerivedCodeAndSubmissionDateForMembers() {
        var dto = request(List.of(GroupMemberRequestDto.builder().name(" Jane ").participantId(4).build()));
        when(access.requireNew("wee", PermissionCode.PARTICIPANT_WRITE)).thenReturn(2);
        when(access.pillarCode(2)).thenReturn("WEE");
        when(participants.isActiveParticipant(4)).thenReturn(true);
        when(groups.saveAndFlush(any())).thenAnswer(call -> {
            ProgrammeGroup row = call.getArgument(0);
            row.setId(3);
            return row;
        });
        var result = intake.submitGroup("wee", dto);
        assertThat(result.isCreated()).isTrue();
        verify(groups).assignGroupCode(3, "GRP-1003");
        verify(groups, times(1)).saveAndFlush(argThat(x -> x.getApprovalStatus() == GroupApprovalStatus.PENDING
                && x.getSubmittedBy() == 7 && x.getProjectId() == null));
        verify(members).saveAll(argThat(rows -> {
            var row = rows.iterator().next();
            return row.getMemberName().equals("Jane") && row.getJoinedOn().equals(LocalDate.parse("2026-10-30"));
        }));
    }

    @Test
    void replaysWithoutChangingGroupOrMembers() {
        var dto = request(List.of());
        when(access.requireNew("wee", PermissionCode.PARTICIPANT_WRITE)).thenReturn(2);
        when(groups.findByClientId(dto.getClientId().toString())).thenReturn(Optional.of(group));
        assertThat(intake.submitGroup("wee", dto).isCreated()).isFalse();
        verify(groups, never()).saveAndFlush(any());
        verifyNoInteractions(members, participants, options);
    }

    @Test
    void refusesReplayIntoAnotherPillar() {
        var dto = request(List.of());
        when(access.requireNew("srhr", PermissionCode.PARTICIPANT_WRITE)).thenReturn(3);
        when(groups.findByClientId(dto.getClientId().toString())).thenReturn(Optional.of(group));
        assertThatThrownBy(() -> intake.submitGroup("srhr", dto)).isInstanceOf(ValidationException.class);
        verify(groups, never()).saveAndFlush(any());
    }

    @Test
    void rejectsDuplicateParticipantsBeforeSaving() {
        var member = GroupMemberRequestDto.builder().name("Jane").participantId(4).build();
        when(access.requireNew("wee", PermissionCode.PARTICIPANT_WRITE)).thenReturn(2);
        when(access.pillarCode(2)).thenReturn("WEE");
        when(participants.isActiveParticipant(4)).thenReturn(true);
        assertThatThrownBy(() -> intake.submitGroup("wee", request(List.of(member, member))))
                .isInstanceOf(ValidationException.class);
        verify(groups, never()).saveAndFlush(any());
    }

    @Test
    void rejectsInactiveParticipantsAndUnsupportedPillars() {
        when(access.requireNew("wee", PermissionCode.PARTICIPANT_WRITE)).thenReturn(2);
        when(access.pillarCode(2)).thenReturn("WEE");
        assertThatThrownBy(() -> intake.submitGroup("wee", request(List.of(
                GroupMemberRequestDto.builder().name("Jane").participantId(4).build())))).isInstanceOf(ValidationException.class);
        when(access.pillarCode(2)).thenReturn("VAWG");
        assertThatThrownBy(() -> intake.submitGroup("wee", request(List.of()))).isInstanceOf(ValidationException.class);
        verify(groups, never()).saveAndFlush(any());
    }

    @Test
    void rejectsInactiveWard() {
        var dto = CreateProgrammeGroupDto.builder().clientId(UUID.randomUUID()).name("Group").typeCode("YSLA")
                .wardId(20).members(List.of()).submittedAt(now).build();
        when(access.requireNew("srhr", PermissionCode.PARTICIPANT_WRITE)).thenReturn(3);
        when(access.pillarCode(3)).thenReturn("SRHR");
        assertThatThrownBy(() -> intake.submitGroup("srhr", dto)).isInstanceOf(ValidationException.class);
        verify(groups, never()).saveAndFlush(any());
    }

    @Test
    void approvalRecordsReviewerAndTime() {
        when(access.group("wee", 3, PermissionCode.GROUP_APPROVE, true)).thenReturn(group);
        approvals.approve("wee", 3);
        assertThat(group.getApprovalStatus()).isEqualTo(GroupApprovalStatus.APPROVED);
        assertThat(group.getApprovedBy()).isEqualTo(7);
        assertThat(group.getApprovedAt()).isEqualTo(now);
        verify(groups).saveAndFlush(group);
    }

    @Test
    void submitterCannotDecideOwnGroup() {
        group.setSubmittedBy(7);
        when(access.group("wee", 3, PermissionCode.GROUP_APPROVE, true)).thenReturn(group);
        assertThatThrownBy(() -> approvals.approve("wee", 3)).isInstanceOf(ForbiddenException.class);
        verify(groups, never()).saveAndFlush(any());
    }

    @Test
    void rejectionIsFinalAndRetainsReason() {
        when(access.group("wee", 3, PermissionCode.GROUP_APPROVE, true)).thenReturn(group);
        approvals.reject("wee", 3, GroupRejectionDto.builder().reason(" Needs review ").build());
        assertThat(group.getApprovalStatus()).isEqualTo(GroupApprovalStatus.REJECTED);
        assertThat(group.getRejectionReason()).isEqualTo("Needs review");
        assertThatThrownBy(() -> approvals.approve("wee", 3)).isInstanceOf(ValidationException.class);
        verify(groups, times(1)).saveAndFlush(any());
    }

    @Test
    void historicalParticipantCannotRejoin() {
        when(access.group("wee", 3, PermissionCode.PARTICIPANT_UPDATE, true)).thenReturn(group);
        when(participants.isActiveParticipant(4)).thenReturn(true);
        when(members.existsByGroupIdAndParticipantId(3, 4)).thenReturn(true);
        assertThatThrownBy(() -> membership.addMember("wee", 3, GroupMemberRequestDto.builder()
                .name("Jane").participantId(4).joinedOn(LocalDate.now()).build())).isInstanceOf(ValidationException.class);
        verify(members, never()).saveAndFlush(any());
    }

    @Test
    void memberChangesPreserveApprovalAndCannotLeaveBeforeJoining() {
        group.setApprovalStatus(GroupApprovalStatus.APPROVED);
        var member = new ProgrammeGroupMember();
        member.setId(10);
        member.setGroupId(3);
        member.setJoinedOn(LocalDate.parse("2026-10-20"));
        when(access.group("wee", 3, PermissionCode.PARTICIPANT_UPDATE, true)).thenReturn(group);
        when(members.findById(10)).thenReturn(Optional.of(member));
        assertThatThrownBy(() -> membership.updateMember("wee", 3, 10, UpdateGroupMemberDto.builder()
                .leftOn(LocalDate.parse("2026-10-19")).build())).isInstanceOf(ValidationException.class);
        var response = membership.updateMember("wee", 3, 10, UpdateGroupMemberDto.builder()
                .name(" Jane ").leftOn(LocalDate.parse("2026-10-21")).build());
        assertThat(response.getName()).isEqualTo("Jane");
        assertThat(group.getApprovalStatus()).isEqualTo(GroupApprovalStatus.APPROVED);
    }

    @Test
    void memberFromAnotherGroupIsNotFound() {
        var member = new ProgrammeGroupMember();
        member.setGroupId(99);
        when(members.findById(10)).thenReturn(Optional.of(member));
        assertThatThrownBy(() -> membership.updateMember("wee", 3, 10, UpdateGroupMemberDto.builder().name("Jane").build()))
                .isInstanceOf(NotFoundException.class);
    }

    private CreateProgrammeGroupDto request(final List<GroupMemberRequestDto> initialMembers) {
        return CreateProgrammeGroupDto.builder().clientId(UUID.randomUUID()).name("Group").typeCode("BUSINESS_SKILLS")
                .members(initialMembers).submittedAt(now).build();
    }
}

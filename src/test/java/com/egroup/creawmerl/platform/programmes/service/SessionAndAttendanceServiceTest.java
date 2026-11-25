package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.people.model.*;
import com.egroup.creawmerl.platform.people.service.assignee.AssigneeService;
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
import java.time.LocalDate;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SessionAndAttendanceServiceTest {
    @Mock ActivitySessionAccess access;
    @Mock ProgrammeAccess programmeAccess;
    @Mock ActivitySessionRepository sessions;
    @Mock ActivityTypeRepository types;
    @Mock ActivityTopicRepository topics;
    @Mock ActivityAttendanceRepository attendance;
    @Mock ProgrammeGroupMemberRepository members;
    @Mock ParticipantDirectoryService participants;
    @Mock LiveEnrollmentService enrollments;
    @Mock AssigneeService assignees;
    @Mock ActivitySessionQueryService queries;
    private ActivitySessionRules sessionRules;
    private AttendanceRules attendanceRules;
    private ActivitySessionUpdateService updates;
    private ActivitySessionIntakeService intake;
    private AttendanceService attendanceService;
    private ActivitySession session;

    @BeforeEach
    void setUp() {
        sessionRules = new ActivitySessionRules(types, topics, assignees, enrollments);
        attendanceRules = new AttendanceRules(participants, enrollments, members, attendance);
        updates = new ActivitySessionUpdateService(access, sessions, sessionRules, new ActivitySessionMapper(), queries);
        intake = new ActivitySessionIntakeService(programmeAccess, sessions, new ActivitySessionMapper(), sessionRules, queries);
        attendanceService = new AttendanceService(access, attendance, attendanceRules, new AttendanceMapper());
        session = new ActivitySession();
        session.setId(8);
        session.setPillarId(3);
        session.setActivityTypeId(10);
        session.setActivityTopicId(11);
        session.setSessionDate(LocalDate.parse("2026-10-28"));
    }

    @Test
    void portalCreateChecksEnrollmentTypeTopicAndEligibleFacilitator() {
        when(programmeAccess.requireNew("srhr", PermissionCode.RECORD_WRITE)).thenReturn(3);
        var type = new ActivityType();
        type.setPillarId(3);
        var topic = new ActivityTopic();
        topic.setActivityTypeId(10);
        when(types.findById(10)).thenReturn(Optional.of(type));
        when(topics.findById(11)).thenReturn(Optional.of(topic));
        when(enrollments.findLiveEnrollment(20)).thenReturn(Optional.of(new LiveEnrollmentDto(20, 7, 3, null, null)));
        intake.createSession("srhr", CreateActivitySessionDto.builder().activityTypeId(10).activityTopicId(11)
                .enrollmentId(20).sessionDate(session.getSessionDate()).facilitatorUserId(6).build());
        verify(assignees).requireAssignable("facilitator_user_id", 3, AssigneeRole.FACILITATOR, PersonKind.STAFF, 6);
        verify(sessions).saveAndFlush(any());
    }

    @Test
    void enrollmentMustBeLiveInSamePillar() {
        when(enrollments.findLiveEnrollment(20)).thenReturn(Optional.of(new LiveEnrollmentDto(20, 7, 2, null, null)));
        assertThatThrownBy(() -> sessionRules.requireEnrollment(3, 20)).isInstanceOf(ValidationException.class);
    }

    @Test
    void topicMustBelongToSelectedType() {
        var topic = new ActivityTopic();
        topic.setActivityTypeId(99);
        when(topics.findById(11)).thenReturn(Optional.of(topic));
        assertThatThrownBy(() -> sessionRules.requireSelections(session, false, true)).isInstanceOf(ValidationException.class);
    }

    @Test
    void retiredSelectionCanRemainOnUnrelatedCorrection() {
        when(access.require("srhr", 8, PermissionCode.RECORD_UPDATE, true)).thenReturn(session);
        session.setVenue("Old venue");
        updates.updateSession("srhr", 8, UpdateActivitySessionDto.builder().venue("").build());
        assertThat(session.getVenue()).isNull();
        assertThat(session.getActivityTypeId()).isEqualTo(10);
        verifyNoInteractions(types, topics, assignees);
    }

    @Test
    void facilitatorSwitchClearsPreviousKindAndChecksTrainerEligibility() {
        when(access.require("srhr", 8, PermissionCode.RECORD_UPDATE, true)).thenReturn(session);
        session.setTrainingModuleCode("BUSINESS_SKILLS");
        session.setFacilitatorUserId(6);
        updates.updateSession("srhr", 8, UpdateActivitySessionDto.builder().facilitatorProfessionalId(15).build());
        assertThat(session.getFacilitatorUserId()).isNull();
        verify(assignees).requireAssignable("facilitator_professional_id", 3, AssigneeRole.TRAINER, PersonKind.PROFESSIONAL, 15);
    }

    @Test
    void sessionDeletionAndRestorationDoNotMutateAttendance() {
        when(access.require("srhr", 8, PermissionCode.RECORD_DELETE, true)).thenReturn(session);
        updates.deleteSession("srhr", 8);
        assertThat(session.isDeleted()).isTrue();
        updates.restoreSession("srhr", 8);
        assertThat(session.isDeleted()).isFalse();
        verifyNoInteractions(attendance);
    }

    @Test
    void deletedSessionCannotBeEditedOrAcceptAttendance() {
        session.setDeleted(true);
        when(access.require("srhr", 8, PermissionCode.RECORD_UPDATE, true)).thenReturn(session);
        assertThatThrownBy(() -> updates.updateSession("srhr", 8, UpdateActivitySessionDto.builder().venue("Town").build()))
                .isInstanceOf(NotFoundException.class);
        when(access.require("srhr", 8, PermissionCode.RECORD_WRITE, true)).thenReturn(session);
        assertThatThrownBy(() -> attendanceService.addAttendance("srhr", 8, CreateAttendanceDto.builder().attendeeName("Jane").build()))
                .isInstanceOf(ValidationException.class);
        verify(attendance, never()).saveAndFlush(any());
    }

    @Test
    void srhrRosterAllowsEnrolledParticipantOutsideGroupButRejectsInactiveAndUnenrolled() {
        var dto = CreateAttendanceDto.builder().participantId(12).build();
        assertThatThrownBy(() -> attendanceRules.requireAttendee(session, dto)).isInstanceOf(ValidationException.class);
        when(participants.isActiveParticipant(12)).thenReturn(true);
        assertThatThrownBy(() -> attendanceRules.requireAttendee(session, dto)).isInstanceOf(ValidationException.class);
        when(enrollments.findLiveEnrollment(12, 3)).thenReturn(Optional.of(new LiveEnrollmentDto(20, 12, 3, null, null)));
        attendanceRules.requireAttendee(session, dto);
        verifyNoInteractions(members);
    }

    @Test
    void duplicateParticipantIncludesDeletedAttendanceHistory() {
        when(participants.isActiveParticipant(12)).thenReturn(true);
        when(enrollments.findLiveEnrollment(12, 3)).thenReturn(Optional.of(new LiveEnrollmentDto(20, 12, 3, null, null)));
        when(attendance.existsBySessionAndRegisteredParticipant(8, 12)).thenReturn(true);
        assertThatThrownBy(() -> attendanceRules.requireAttendee(session, CreateAttendanceDto.builder().participantId(12).build()))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void weeMemberMustBeCurrentAndBelongToSessionGroup() {
        session.setGroupId(3);
        var member = new ProgrammeGroupMember();
        member.setGroupId(99);
        when(members.findById(12)).thenReturn(Optional.of(member));
        var dto = CreateAttendanceDto.builder().groupMemberId(12).build();
        assertThatThrownBy(() -> attendanceRules.requireAttendee(session, dto)).isInstanceOf(ValidationException.class);
        member.setGroupId(3);
        member.setLeftOn(LocalDate.parse("2026-10-27"));
        assertThatThrownBy(() -> attendanceRules.requireAttendee(session, dto)).isInstanceOf(ValidationException.class);
        member.setLeftOn(null);
        attendanceRules.requireAttendee(session, dto);
        when(attendance.existsBySessionIdAndGroupMemberId(8, 12)).thenReturn(true);
        assertThatThrownBy(() -> attendanceRules.requireAttendee(session, dto)).isInstanceOf(ValidationException.class);
    }

    @Test
    void attendanceRemovalAndRestorePreserveHistoricalIdentity() {
        when(access.require("srhr", 8, PermissionCode.RECORD_DELETE, true)).thenReturn(session);
        var row = new ActivityAttendance();
        row.setId(40);
        row.setSessionId(8);
        row.setGroupMemberId(12);
        when(attendance.findById(40)).thenReturn(Optional.of(row));
        attendanceService.deleteAttendance("srhr", 8, 40);
        assertThat(row.isDeleted()).isTrue();
        var restored = attendanceService.restoreAttendance("srhr", 8, 40);
        assertThat(restored.isDeleted()).isFalse();
        assertThat(restored.getGroupMemberId()).isEqualTo(12);
        verifyNoInteractions(participants, members);
        session.setDeleted(true);
        assertThatThrownBy(() -> attendanceService.restoreAttendance("srhr", 8, 40)).isInstanceOf(ValidationException.class);
    }

    @Test
    void participantAlreadyRecordedViaAnotherIdentityCannotBeAddedAsMember() {
        session.setGroupId(3);
        var member = new ProgrammeGroupMember();
        member.setGroupId(3);
        member.setParticipantId(12);
        when(members.findById(40)).thenReturn(Optional.of(member));
        when(attendance.existsBySessionAndRegisteredParticipant(8, 12)).thenReturn(true);
        assertThatThrownBy(() -> attendanceRules.requireAttendee(session, CreateAttendanceDto.builder().groupMemberId(40).build()))
                .isInstanceOf(ValidationException.class);
    }
}

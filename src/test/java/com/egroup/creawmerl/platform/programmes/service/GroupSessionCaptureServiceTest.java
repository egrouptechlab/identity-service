package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.GroupActivityMapper;
import com.egroup.creawmerl.platform.programmes.model.*;
import com.egroup.creawmerl.platform.programmes.repository.*;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.shared.security.PermissionCode;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GroupSessionCaptureServiceTest {
    @Mock ProgrammeAccess access;
    @Mock ActivitySessionRules sessionRules;
    @Mock ActivitySessionRepository sessions;
    @Mock ActivityTypeRepository types;
    @Mock ActivityTopicRepository topics;
    @Mock ProgrammeGroupRepository groups;
    @Mock ActivityAttendanceRepository attendance;
    @Mock GroupActivityQueryService queries;
    @Mock DocumentCaptureService documents;
    @Mock ProgrammeOptions options;
    private GroupSessionCaptureService service;
    private ProgrammeGroup group;
    private final Instant occurredAt = Instant.parse("2026-10-28T22:30:00Z");
    private final UUID clientId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new GroupSessionCaptureService(access, new GroupActivityRules(access), sessionRules,
                sessions, types, topics, groups, attendance, new GroupActivityMapper(), queries, documents, options);
        group = new ProgrammeGroup();
        group.setId(3);
        group.setPillarId(3);
        group.setApprovalStatus(GroupApprovalStatus.APPROVED);
        when(access.group(3, PermissionCode.RECORD_WRITE, true)).thenReturn(group);
    }

    @Test
    void srhrCaptureUsesUtcDateTypeTopicAndOtherFacilitator() {
        when(access.pillarCode(3)).thenReturn("SRHR");
        var type = new ActivityType();
        type.setId(10);
        when(types.findByPillarIdAndCode(3, "HEALTH_TALK")).thenReturn(Optional.of(type));
        var topic = new ActivityTopic();
        topic.setId(11);
        when(topics.findByActivityTypeIdAndCode(10, "HEALTH")).thenReturn(Optional.of(topic));
        when(sessions.saveAndFlush(any())).thenAnswer(call -> {
            ActivitySession row = call.getArgument(0);
            row.setId(20);
            return row;
        });
        var request = srhrRequest();
        assertThat(service.captureSrhrSession(3, request).isCreated()).isTrue();
        verify(sessions).saveAndFlush(argThat(row -> row.getSessionDate().equals(LocalDate.parse("2026-10-28"))
                && row.getActivityTypeId() == 10 && row.getActivityTopicId() == 11
                && row.getNotes().equals("Facilitator: Jane") && row.getGroupId() == 3 && row.getPillarId() == 3));
        verify(documents).attachFieldDocuments(new DocumentOwnerDto(DocumentOwnerType.ACTIVITY_SESSION, 20, null),
                "SRHR_GROUP_SESSION", 3, List.of());
        assertThat(group.getLastActivityAt()).isEqualTo(occurredAt);
    }

    @Test
    void rejectsUnapprovedGroupWithExactCodeBeforeWriting() {
        when(access.pillarCode(3)).thenReturn("SRHR");
        group.setApprovalStatus(GroupApprovalStatus.PENDING);
        assertThatThrownBy(() -> service.captureSrhrSession(3, srhrRequest()))
                .isInstanceOfSatisfying(ValidationException.class, error ->
                        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.GROUP_NOT_APPROVED));
        verify(sessions, never()).saveAndFlush(any());
        verifyNoInteractions(documents, types);
    }

    @Test
    void replaysOriginalCaptureEvenIfGroupWasLaterRetiredWithoutWriting() {
        when(access.pillarCode(3)).thenReturn("SRHR");
        group.setStatus("INACTIVE");
        var row = new ActivitySession();
        row.setGroupId(3);
        when(sessions.findByClientId(clientId.toString())).thenReturn(Optional.of(row));
        var stored = GroupActivityRecordDto.<SrhrGroupSessionAnswersDto>builder().clientId(clientId.toString()).build();
        when(queries.srhrRecord(row)).thenReturn(stored);
        var result = service.captureSrhrSession(3, srhrRequest());
        assertThat(result.isCreated()).isFalse();
        assertThat(result.getRecord()).isSameAs(stored);
        verify(sessions, never()).saveAndFlush(any());
        verifyNoInteractions(documents, types, attendance);
    }

    @Test
    void identifierCannotReplayIntoAnotherGroupOrForm() {
        when(access.pillarCode(3)).thenReturn("SRHR");
        var row = new ActivitySession();
        row.setGroupId(99);
        when(sessions.findByClientId(clientId.toString())).thenReturn(Optional.of(row));
        assertThatThrownBy(() -> service.captureSrhrSession(3, srhrRequest())).isInstanceOf(ValidationException.class);
        row.setGroupId(3);
        row.setTrainingModuleCode("BUSINESS_SKILLS");
        assertThatThrownBy(() -> service.captureSrhrSession(3, srhrRequest())).isInstanceOf(ValidationException.class);
        verifyNoInteractions(queries, documents);
    }

    @Test
    void rejectsRetiredActivityType() {
        when(access.pillarCode(3)).thenReturn("SRHR");
        var type = new ActivityType();
        type.setStatus("INACTIVE");
        when(types.findByPillarIdAndCode(3, "HEALTH_TALK")).thenReturn(Optional.of(type));
        assertThatThrownBy(() -> service.captureSrhrSession(3, srhrRequest())).isInstanceOf(ValidationException.class);
        verify(sessions, never()).saveAndFlush(any());
    }

    @Test
    void weeCaptureValidatesConfiguredParentsAndKeepsActivityTypeNull() {
        when(access.pillarCode(3)).thenReturn("WEE");
        when(sessions.saveAndFlush(any())).thenAnswer(call -> {
            ActivitySession row = call.getArgument(0);
            row.setId(20);
            return row;
        });
        group.setLastActivityAt(occurredAt.plusSeconds(60));
        var request = WeeGroupTrainingSessionRequestDto.builder().clientId(clientId).occurredAt(occurredAt)
                .answers(WeeGroupTrainingSessionAnswersDto.builder().sessionDate(LocalDate.parse("2026-10-28"))
                        .trainingModule("BUSINESS_SKILLS").topic("PRICING_PROFIT").duration("ONE_HOUR")
                        .trainer(SessionFacilitatorDto.builder().type("USER").id(7).build()).build()).build();
        service.captureWeeSession(3, request);
        verify(options).requireOption("WEE_TRAINING_MODULE", "BUSINESS_SKILLS", null, "answers.trainingModule");
        verify(options).requireOption("WEE_TRAINING_TOPIC", "PRICING_PROFIT", "BUSINESS_SKILLS", "answers.topic");
        verify(options).requireOption("SESSION_DURATION", "ONE_HOUR", null, "answers.duration");
        verify(sessions).saveAndFlush(argThat(row -> row.getActivityTypeId() == null && row.getActivityTopicId() == null
                && row.getFacilitatorUserId() == 7 && row.getTrainingTopicCode().equals("PRICING_PROFIT")));
        assertThat(group.getLastActivityAt()).isEqualTo(occurredAt.plusSeconds(60));
    }

    private SrhrGroupSessionRequestDto srhrRequest() {
        return SrhrGroupSessionRequestDto.builder().clientId(clientId).occurredAt(occurredAt)
                .answers(SrhrGroupSessionAnswersDto.builder().activityType("HEALTH_TALK").topicArea("HEALTH").topic(" Topic ")
                        .facilitator(SessionFacilitatorDto.builder().type("OTHER").name(" Jane ").build()).build()).build();
    }
}

package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.programmes.dto.AttendedSessionDto;
import com.egroup.creawmerl.platform.programmes.dto.ChannelGroupDto;
import com.egroup.creawmerl.platform.programmes.mapper.ProgrammeChannelMapper;
import com.egroup.creawmerl.platform.programmes.model.ActivitySession;
import com.egroup.creawmerl.platform.programmes.model.GroupApprovalStatus;
import com.egroup.creawmerl.platform.programmes.model.ProgrammeGroup;
import com.egroup.creawmerl.platform.programmes.model.ProgrammeGroupMember;
import com.egroup.creawmerl.platform.programmes.repository.ActivitySessionRepository;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTopicRepository;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTypeRepository;
import com.egroup.creawmerl.platform.programmes.repository.ProgrammeGroupMemberRepository;
import com.egroup.creawmerl.platform.programmes.repository.ProgrammeGroupRepository;
import com.egroup.creawmerl.shared.config.ConfigListItem;
import com.egroup.creawmerl.shared.config.ReferenceProperties;
import com.egroup.creawmerl.shared.model.RecordStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static com.egroup.creawmerl.support.LookupRows.activityType;
import static com.egroup.creawmerl.support.LookupRows.topic;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProgrammeChannelQueryService: a participant's groups and attended sessions, for the channels")
class ProgrammeChannelQueryServiceTest {

    private static final int WEE = 2;
    private static final int SRHR = 3;
    private static final int PARTICIPANT = 7;
    private static final LocalDate SINCE = LocalDate.of(2026, 9, 9);

    @Mock
    private ProgrammeGroupMemberRepository memberRepository;
    @Mock
    private ProgrammeGroupRepository groupRepository;
    @Mock
    private ActivitySessionRepository sessionRepository;
    @Mock
    private ActivityTypeRepository activityTypeRepository;
    @Mock
    private ActivityTopicRepository activityTopicRepository;
    @Mock
    private PillarService pillarService;

    private ProgrammeChannelQueryService service;

    @BeforeEach
    void setUp() {
        ReferenceProperties lists = new ReferenceProperties(Map.of(
                "SRHR_GROUP_TYPE", List.of(new ConfigListItem("MENTORSHIP", "Mentorship", 1, true, null)),
                "WEE_TRAINING_TRACK", List.of(new ConfigListItem("BUSINESS_SKILLS", "Business skills", 2, true, null)),
                "WEE_TRAINING_TOPIC", List.of(new ConfigListItem("PRICING", "Pricing your goods", 1, true, "MODULE_2"))));
        service = new ProgrammeChannelQueryService(memberRepository, groupRepository, sessionRepository, activityTypeRepository,
                activityTopicRepository, pillarService, new ProgrammeOptions(lists), new ProgrammeChannelMapper());
        when(pillarService.findCodesById()).thenReturn(Map.of(WEE, "WEE", SRHR, "SRHR"));
        when(activityTypeRepository.findAllById(anyCollection())).thenReturn(List.of());
        when(activityTopicRepository.findAllById(anyCollection())).thenReturn(List.of());
        when(groupRepository.findAllById(anyCollection())).thenReturn(List.of());
    }

    private static ProgrammeGroup group(final int id, final int pillarId, final String name, final String typeCode,
                                        final Consumer<ProgrammeGroup> change) {
        ProgrammeGroup group = new ProgrammeGroup();
        group.setId(id);
        group.setPillarId(pillarId);
        group.setName(name);
        group.setTypeCode(typeCode);
        group.setApprovalStatus(GroupApprovalStatus.APPROVED);
        change.accept(group);
        return group;
    }

    private static ProgrammeGroupMember membership(final int id, final int groupId) {
        ProgrammeGroupMember member = new ProgrammeGroupMember();
        member.setId(id);
        member.setGroupId(groupId);
        member.setParticipantId(PARTICIPANT);
        return member;
    }

    @Test
    @DisplayName("current groups are the approved, active ones the participant belongs to, with their name and type")
    void currentGroups() {
        when(memberRepository.findCurrentMemberships(PARTICIPANT)).thenReturn(List.of(membership(1, 31), membership(2, 32), membership(3, 33)));
        when(groupRepository.findAllById(anyCollection())).thenReturn(List.of(
                group(31, SRHR, "Kibera Young Mothers Club", "MENTORSHIP", g -> { }),
                group(32, WEE, "Pending group", "BUSINESS_SKILLS", g -> g.setApprovalStatus(GroupApprovalStatus.PENDING)),
                group(33, WEE, "Retired group", "BUSINESS_SKILLS", g -> g.setStatus(RecordStatus.INACTIVE.name()))));

        List<ChannelGroupDto> groups = service.findCurrentGroups(PARTICIPANT);

        assertThat(groups).extracting("groupId", "pillarId", "name", "typeCode", "typeName", "status")
                .containsExactly(tuple(31, SRHR, "Kibera Young Mothers Club", "MENTORSHIP", "Mentorship", "ACTIVE"));
    }

    @Test
    @DisplayName("attended sessions carry their group, activity type, topic and venue, never the notes")
    void attendedSessions() {
        ActivitySession srhr = new ActivitySession();
        srhr.setId(9921);
        srhr.setPillarId(SRHR);
        srhr.setSessionDate(LocalDate.of(2026, 10, 14));
        srhr.setGroupId(31);
        srhr.setActivityTypeId(8);
        srhr.setActivityTopicId(80);
        srhr.setVenue("Kibera hall");
        srhr.setNotes("private session notes");
        ActivitySession weeTraining = new ActivitySession();
        weeTraining.setId(9922);
        weeTraining.setPillarId(WEE);
        weeTraining.setEnrollmentId(52);
        weeTraining.setSessionDate(LocalDate.of(2026, 10, 15));
        weeTraining.setTrainingModuleCode("MODULE_2");
        weeTraining.setTrainingTopicCode("PRICING");
        when(sessionRepository.findAttendedBy(PARTICIPANT, SINCE)).thenReturn(List.of(srhr, weeTraining));
        when(groupRepository.findAllById(anyCollection())).thenReturn(List.of(group(31, SRHR, "Kibera Young Mothers Club", "MENTORSHIP", g -> { })));
        when(activityTypeRepository.findAllById(anyCollection())).thenReturn(List.of(activityType(8, SRHR, "HEALTH_CLUB", "Health club")));
        when(activityTopicRepository.findAllById(anyCollection())).thenReturn(List.of(topic(80, 8, "CONTRACEPTION", "Contraception choices", 1)));

        List<AttendedSessionDto> sessions = service.findAttendedSessions(PARTICIPANT, SINCE);

        assertThat(sessions).extracting("id", "pillarId", "date", "groupName", "groupTypeCode", "activityTypeName", "topicName", "venue")
                .containsExactly(
                        tuple(9921, SRHR, LocalDate.of(2026, 10, 14), "Kibera Young Mothers Club", "MENTORSHIP", "Health club",
                                "Contraception choices", "Kibera hall"),
                        tuple(9922, WEE, LocalDate.of(2026, 10, 15), null, null, null, "Pricing your goods", null));
        assertThat(sessions.toString()).doesNotContain("private");
    }
}

package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.programmes.dto.AttendedSessionDto;
import com.egroup.creawmerl.platform.programmes.dto.ChannelGroupDto;
import com.egroup.creawmerl.platform.programmes.mapper.ProgrammeChannelMapper;
import com.egroup.creawmerl.platform.programmes.model.ActivitySession;
import com.egroup.creawmerl.platform.programmes.model.ActivityTopic;
import com.egroup.creawmerl.platform.programmes.model.ActivityType;
import com.egroup.creawmerl.platform.programmes.model.GroupApprovalStatus;
import com.egroup.creawmerl.platform.programmes.model.ProgrammeGroup;
import com.egroup.creawmerl.platform.programmes.model.ProgrammeGroupMember;
import com.egroup.creawmerl.platform.programmes.repository.ActivitySessionRepository;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTopicRepository;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTypeRepository;
import com.egroup.creawmerl.platform.programmes.repository.ProgrammeGroupMemberRepository;
import com.egroup.creawmerl.platform.programmes.repository.ProgrammeGroupRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A participant's groups and the sessions they attended, for the participant channels: names, types, topics and
 * venues, never notes, summaries or facilitators. Groups count only while the membership is live and the group
 * is approved and active. No permission is checked here: the channel API serves the participant's own.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProgrammeChannelQueryService {

    private static final String TRAINING_TOPIC_LIST = "WEE_TRAINING_TOPIC";

    private final ProgrammeGroupMemberRepository memberRepository;
    private final ProgrammeGroupRepository groupRepository;
    private final ActivitySessionRepository sessionRepository;
    private final ActivityTypeRepository activityTypeRepository;
    private final ActivityTopicRepository activityTopicRepository;
    private final PillarService pillarService;
    private final ProgrammeOptions options;
    private final ProgrammeChannelMapper mapper;

    public List<ChannelGroupDto> findCurrentGroups(final int participantId) {
        Map<Integer, ProgrammeGroupMember> memberships = memberRepository.findCurrentMemberships(participantId).stream()
                .collect(Collectors.toMap(ProgrammeGroupMember::getGroupId, Function.identity(), (first, second) -> first));
        Map<Integer, String> pillarCodes = pillarService.findCodesById();
        return groupRepository.findAllById(memberships.keySet()).stream()
                .filter(group -> group.isActive() && group.getApprovalStatus() == GroupApprovalStatus.APPROVED)
                .map(group -> mapper.toGroupDto(group, memberships.get(group.getId()), typeName(group, pillarCodes)))
                .toList();
    }

    /** Live sessions on or after {@code since} the participant attended, in person or as a group member. */
    public List<AttendedSessionDto> findAttendedSessions(final int participantId, final LocalDate since) {
        List<ActivitySession> sessions = sessionRepository.findAttendedBy(participantId, since);
        Map<Integer, ProgrammeGroup> groups = byId(groupRepository.findAllById(ids(sessions, ActivitySession::getGroupId)), ProgrammeGroup::getId);
        Map<Integer, String> typeNames = activityTypeRepository.findAllById(ids(sessions, ActivitySession::getActivityTypeId)).stream()
                .collect(Collectors.toMap(ActivityType::getId, ActivityType::getName));
        Map<Integer, String> topicNames = activityTopicRepository.findAllById(ids(sessions, ActivitySession::getActivityTopicId)).stream()
                .collect(Collectors.toMap(ActivityTopic::getId, ActivityTopic::getName));
        return sessions.stream()
                .map(session -> mapper.toAttendedDto(session, groups.get(session.getGroupId()), typeNames.get(session.getActivityTypeId()),
                        topicName(session, topicNames)))
                .toList();
    }

    private String typeName(final ProgrammeGroup group, final Map<Integer, String> pillarCodes) {
        return options.findLabel(ProgrammeOptions.groupTypeList(pillarCodes.get(group.getPillarId())), group.getTypeCode());
    }

    /** The activity topic's name, or a WEE training session's topic label. */
    private String topicName(final ActivitySession session, final Map<Integer, String> topicNames) {
        String topic = topicNames.get(session.getActivityTopicId());
        return topic != null ? topic : options.findLabel(TRAINING_TOPIC_LIST, session.getTrainingTopicCode());
    }

    private static List<Integer> ids(final Collection<ActivitySession> sessions, final Function<ActivitySession, Integer> id) {
        return sessions.stream().map(id).filter(Objects::nonNull).distinct().toList();
    }

    private static <T> Map<Integer, T> byId(final Collection<T> rows, final Function<T, Integer> id) {
        return rows.stream().collect(Collectors.toMap(id, Function.identity()));
    }
}

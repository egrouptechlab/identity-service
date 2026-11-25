package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.programmes.dto.CurriculumMetricsDto;
import com.egroup.creawmerl.platform.programmes.dto.SessionActivityTypeDto;
import com.egroup.creawmerl.platform.programmes.dto.SessionCoverageDto;
import com.egroup.creawmerl.platform.programmes.dto.SessionMetricsDto;
import com.egroup.creawmerl.platform.programmes.mapper.ProgrammeMetricsMapper;
import com.egroup.creawmerl.platform.programmes.model.ActivityTopic;
import com.egroup.creawmerl.platform.programmes.model.ActivityType;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTopicRepository;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTypeRepository;
import com.egroup.creawmerl.platform.programmes.repository.OtherTopicDeliveryRow;
import com.egroup.creawmerl.platform.programmes.repository.ParticipantAttendanceRow;
import com.egroup.creawmerl.platform.programmes.repository.ProgrammeMetricsRepository;
import com.egroup.creawmerl.platform.programmes.repository.TopicDeliveryRow;
import com.egroup.creawmerl.platform.programmes.repository.TrainingDeliveryRow;
import com.egroup.creawmerl.shared.config.ConfigListItem;
import com.egroup.creawmerl.shared.config.ReferenceProperties;
import com.egroup.creawmerl.shared.model.RecordStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Session and curriculum counts for the pillar summaries. Dates bound the sessions counted ({@code null} for no
 * bound), and a session tied to an enrolment counts only under the live {@code enrollmentIds}. No permission is
 * checked here: callers check the route's pillar.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProgrammeMetricsService {

    /** An in-progress participant with no attendance for this many days is behind. */
    static final int BEHIND_AFTER_DAYS = 30;

    private final ProgrammeMetricsRepository metricsRepository;
    private final ActivityTypeRepository typeRepository;
    private final ActivityTopicRepository topicRepository;
    private final ReferenceProperties properties;
    private final ProgrammeMetricsMapper metricsMapper;

    /**
     * The pillar's sessions, the people who attended them, and each active activity type's topics with their
     * sessions; {@code withTrainingModules} adds the WEE training modules and their topics.
     */
    public SessionMetricsDto summariseSessions(final int pillarId, final Collection<Integer> enrollmentIds, final boolean withTrainingModules,
                                               final LocalDate from, final LocalDate to) {
        List<SessionCoverageDto> coverage = new ArrayList<>(listTypeCoverage(pillarId, enrollmentIds, from, to));
        if (withTrainingModules) coverage.addAll(listTrainingCoverage(pillarId, enrollmentIds, from, to));
        return metricsMapper.toSessionMetrics(countSessions(pillarId, enrollmentIds, from, to), countPeopleReached(pillarId, enrollmentIds, from, to), coverage);
    }

    public long countSessions(final int pillarId, final Collection<Integer> enrollmentIds, final LocalDate from, final LocalDate to) {
        return metricsRepository.countSessions(pillarId, enrollmentIds, from, to);
    }

    /** Distinct people on the attendance of the pillar's sessions. */
    public long countPeopleReached(final int pillarId, final Collection<Integer> enrollmentIds, final LocalDate from, final LocalDate to) {
        return metricsRepository.countPeopleReached(pillarId, enrollmentIds, from, to);
    }

    /**
     * Places each of {@code participantIds} by the distinct planned topics (active topics of the pillar's active
     * types) they have attended: none, some or all.
     */
    public CurriculumMetricsDto countCurriculum(final int pillarId, final Collection<Integer> enrollmentIds, final Set<Integer> participantIds,
                                                final LocalDate today) {
        Set<Integer> plannedTopicIds = listActiveTopics(listActiveTypes(pillarId)).stream().map(ActivityTopic::getId).collect(Collectors.toSet());
        List<ParticipantAttendanceRow> started = metricsRepository.findParticipantAttendance(pillarId, enrollmentIds, plannedTopicIds).stream()
                .filter(row -> participantIds.contains(row.participantId()) && row.plannedTopics() > 0)
                .toList();
        long completed = started.stream().filter(row -> row.plannedTopics() >= plannedTopicIds.size()).count();
        LocalDate behindBefore = today.minusDays(BEHIND_AFTER_DAYS);
        long behind = started.stream()
                .filter(row -> row.plannedTopics() < plannedTopicIds.size() && row.lastAttended().isBefore(behindBefore))
                .count();
        return metricsMapper.toCurriculum(participantIds.size(), started.size() - completed, completed, behind);
    }

    private List<SessionCoverageDto> listTypeCoverage(final int pillarId, final Collection<Integer> enrollmentIds, final LocalDate from, final LocalDate to) {
        List<ActivityType> types = listActiveTypes(pillarId);
        if (types.isEmpty()) return List.of();
        Map<Integer, List<ActivityTopic>> topicsByType = listActiveTopics(types).stream()
                .collect(Collectors.groupingBy(ActivityTopic::getActivityTypeId));
        Map<Integer, TopicDeliveryRow> deliveriesByTopic = metricsRepository.findTopicDeliveries(pillarId, enrollmentIds, from, to).stream()
                .collect(Collectors.toMap(TopicDeliveryRow::topicId, Function.identity()));
        Map<Integer, List<OtherTopicDeliveryRow>> otherTopicsByType = metricsRepository.findOtherTopicDeliveries(pillarId, enrollmentIds, from, to).stream()
                .collect(Collectors.groupingBy(OtherTopicDeliveryRow::activityTypeId));
        return types.stream().map(type -> metricsMapper.toCoverage(type, topicsByType.getOrDefault(type.getId(), List.of()),
                deliveriesByTopic, otherTopicsByType.getOrDefault(type.getId(), List.of()))).toList();
    }

    private List<SessionCoverageDto> listTrainingCoverage(final int pillarId, final Collection<Integer> enrollmentIds, final LocalDate from, final LocalDate to) {
        List<ConfigListItem> topics = listActiveOptions("WEE_TRAINING_TOPIC");
        Map<String, Map<String, TrainingDeliveryRow>> deliveriesByModule = metricsRepository.findTrainingDeliveries(pillarId, enrollmentIds, from, to).stream()
                .filter(row -> row.topicCode() != null)
                .collect(Collectors.groupingBy(TrainingDeliveryRow::moduleCode,
                        Collectors.toMap(TrainingDeliveryRow::topicCode, Function.identity())));
        return listActiveOptions("WEE_TRAINING_MODULE").stream().map(module -> metricsMapper.toTrainingCoverage(module,
                topics.stream().filter(topic -> module.code().equals(topic.parentCode())).toList(),
                deliveriesByModule.getOrDefault(module.code(), Map.of()))).toList();
    }

    private List<ActivityType> listActiveTypes(final int pillarId) {
        return typeRepository.findByPillarIdAndStatusAndDeletedFalseOrderByNameAscIdAsc(pillarId, RecordStatus.ACTIVE.name());
    }

    private List<ActivityTopic> listActiveTopics(final List<ActivityType> types) {
        return types.isEmpty() ? List.of() : topicRepository.findByActivityTypeIdInAndStatusAndDeletedFalseOrderBySequenceNoAscIdAsc(
                types.stream().map(ActivityType::getId).toList(), RecordStatus.ACTIVE.name());
    }

    private List<ConfigListItem> listActiveOptions(final String list) {
        return properties.lists().getOrDefault(list, List.of()).stream()
                .filter(ConfigListItem::active)
                .sorted(Comparator.comparingInt(ConfigListItem::order))
                .toList();
    }

    /** The activity type of each of these sessions that has one, by session id. */
    public Map<Integer, SessionActivityTypeDto> findSessionActivityTypes(final Collection<Integer> sessionIds) {
        return sessionIds.isEmpty() ? Map.of() : metricsRepository.findActivityTypes(sessionIds);
    }
}

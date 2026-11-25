package com.egroup.creawmerl.platform.programmes.mapper;

import com.egroup.creawmerl.platform.programmes.dto.CoverageTopicDto;
import com.egroup.creawmerl.platform.programmes.dto.CurriculumMetricsDto;
import com.egroup.creawmerl.platform.programmes.dto.OtherTopicDto;
import com.egroup.creawmerl.platform.programmes.dto.SessionCoverageDto;
import com.egroup.creawmerl.platform.programmes.dto.SessionMetricsDto;
import com.egroup.creawmerl.platform.programmes.model.ActivityTopic;
import com.egroup.creawmerl.platform.programmes.model.ActivityType;
import com.egroup.creawmerl.platform.programmes.repository.OtherTopicDeliveryRow;
import com.egroup.creawmerl.platform.programmes.repository.TopicDeliveryRow;
import com.egroup.creawmerl.platform.programmes.repository.TrainingDeliveryRow;
import com.egroup.creawmerl.shared.config.ConfigListItem;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Builds the session and curriculum metrics of the pillar summaries. */
@Component
public class ProgrammeMetricsMapper {

    public SessionMetricsDto toSessionMetrics(final long sessionsHeld, final long peopleReached, final List<SessionCoverageDto> coverage) {
        return SessionMetricsDto.builder()
                .sessionsHeld(sessionsHeld)
                .peopleReached(peopleReached)
                .coverage(coverage)
                .build();
    }

    public SessionCoverageDto toCoverage(final ActivityType type, final List<ActivityTopic> topics,
                                         final Map<Integer, TopicDeliveryRow> deliveriesByTopic, final List<OtherTopicDeliveryRow> otherTopics) {
        return SessionCoverageDto.builder()
                .activityTypeId(type.getId())
                .name(type.getName())
                .topics(topics.stream().map(topic -> {
                    TopicDeliveryRow delivery = deliveriesByTopic.get(topic.getId());
                    return toTopic(topic.getId(), topic.getName(), topic.getSequenceNo(),
                            delivery == null ? 0 : delivery.sessions(), delivery == null ? null : delivery.lastDelivered());
                }).toList())
                .otherTopics(otherTopics.stream().map(other -> OtherTopicDto.builder()
                        .name(other.name())
                        .sessions(other.sessions())
                        .lastDelivered(other.lastDelivered())
                        .build()).toList())
                .build();
    }

    /** A WEE training module and its topics, from the {@code WEE_TRAINING_MODULE} and {@code WEE_TRAINING_TOPIC} lists. */
    public SessionCoverageDto toTrainingCoverage(final ConfigListItem module, final List<ConfigListItem> topics,
                                                 final Map<String, TrainingDeliveryRow> deliveriesByTopicCode) {
        return SessionCoverageDto.builder()
                .name(module.label())
                .topics(topics.stream().map(topic -> {
                    TrainingDeliveryRow delivery = deliveriesByTopicCode.get(topic.code());
                    return toTopic(null, topic.label(), topic.order(),
                            delivery == null ? 0 : delivery.sessions(), delivery == null ? null : delivery.lastDelivered());
                }).toList())
                .otherTopics(List.of())
                .build();
    }

    public CurriculumMetricsDto toCurriculum(final long participants, final long inProgress, final long completed, final long behind) {
        return CurriculumMetricsDto.builder()
                .participants(participants)
                .notStarted(participants - inProgress - completed)
                .inProgress(inProgress)
                .completed(completed)
                .behind(behind)
                .build();
    }

    private static CoverageTopicDto toTopic(final Integer topicId, final String name, final int sequenceNo,
                                            final long sessions, final LocalDate lastDelivered) {
        return CoverageTopicDto.builder()
                .topicId(topicId)
                .name(name)
                .sequenceNo(sequenceNo)
                .sessions(sessions)
                .lastDelivered(lastDelivered)
                .build();
    }
}

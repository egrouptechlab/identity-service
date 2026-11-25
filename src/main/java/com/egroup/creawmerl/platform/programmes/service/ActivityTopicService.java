package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.programmes.dto.ActivityTopicResponseDto;
import com.egroup.creawmerl.platform.programmes.dto.CreateActivityTopicDto;
import com.egroup.creawmerl.platform.programmes.dto.UpdateActivityTopicDto;
import com.egroup.creawmerl.platform.programmes.mapper.ActivityTopicMapper;
import com.egroup.creawmerl.platform.programmes.model.ActivityTopic;
import com.egroup.creawmerl.platform.programmes.model.ActivityType;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTopicRepository;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTypeRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.MapUtils;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;
import static com.egroup.creawmerl.shared.lookup.LookupRules.generateCode;
import static com.egroup.creawmerl.shared.lookup.LookupRules.isReactivated;
import static com.egroup.creawmerl.shared.lookup.LookupRules.linkedIds;
import static com.egroup.creawmerl.shared.lookup.LookupRules.requireSameParent;
import static com.egroup.creawmerl.shared.lookup.LookupRules.requireUniqueName;
import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;
import static com.egroup.creawmerl.shared.lookup.LookupRules.describeChange;

/**
 * The topics an activity type covers, in sequence, under {@code /activity-topics} (portal contract,
 * Lookups). Name and code are unique within the activity type; the code is generated from the name
 * on create and never changes. The activity type is fixed after create, and must be active to
 * create or reactivate under it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityTopicService {

    /** A change of no fields, for deleting and restoring. */
    private static final UpdateActivityTopicDto NO_CHANGES = UpdateActivityTopicDto.builder().build();


    private final ActivityTopicRepository activityTopicRepository;
    private final ActivityTypeRepository activityTypeRepository;
    private final ActivityTopicMapper activityTopicMapper;

    /**
     * A page of activity topics, each with its activity type's name.
     * under the global {@code READ} gate.
     */
    @Transactional(readOnly = true)
    public PaginatedResponseDto<ActivityTopicResponseDto> listActivityTopics(final LookupFiltersDto filters) {
        Page<ActivityTopic> page = activityTopicRepository.findWithFilters(filters, filters.toPageable());
        Map<Integer, ActivityType> activityTypes = MapUtils.indexBy(
                activityTypeRepository.findAllById(linkedIds(page, ActivityTopic::getActivityTypeId)), ActivityType::getId);
        return PaginatedResponseDto.from(page, topic -> {
            ActivityType activityType = activityTypes.get(topic.getActivityTypeId());
            return activityTopicMapper.toDto(topic, activityType == null ? null : activityType.getName());
        });
    }

    /** The {@code ACTIVITY_TOPIC} options in {@code /references}: every topic that isn't deleted, in sequence. */
    @Transactional(readOnly = true)
    public List<ReferenceListItemResponseDto> listOptions() {
        return activityTopicRepository.findByDeletedFalseOrderBySequenceNoAscIdAsc().stream().map(activityTopicMapper::toListItemDto).toList();
    }

    /** Creates under the global {@code WRITE} gate; 422 when the activity type isn't active or the name is taken within it. */
    @Auditable
    @Transactional
    public ActivityTopicResponseDto createActivityTopic(final CreateActivityTopicDto dto) {
        ActivityType activityType = activityTypeRepository.findById(dto.activityTypeId()).filter(ActivityType::isActive)
                .orElseThrow(() -> ValidationException.field("activity_type_id", "Choose an active activity type."));
        String name = dto.name().trim();
        requireUniqueName(activityTopicRepository.findByActivityTypeIdAndNameIgnoreCase(activityType.getId(), name), null);

        ActivityTopic topic = new ActivityTopic();
        topic.setActivityTypeId(activityType.getId());
        topic.setName(name);
        topic.setDescription(trimToNull(dto.description()));
        topic.setSequenceNo(dto.sequenceNo());
        topic.setCode(generateCode(name, code -> activityTopicRepository.existsByActivityTypeIdAndCode(activityType.getId(), code)));
        activityTopicRepository.saveAndFlush(topic);
        log.info("[ACTIVITY_TOPIC][Create] activity topic created: topicId={}", topic.getId());
        return activityTopicMapper.toDto(topic, activityType.getName());
    }

    /**
     * Updates under the global {@code UPDATE} gate; 404 when the topic doesn't exist. 422 on a different {@code activity_type_id}, a taken name,
     * or reactivation under an inactive activity type.
     */
    @Auditable(payloadIndex = 1)
    @Transactional
    public ActivityTopicResponseDto updateActivityTopic(final int topicId, final UpdateActivityTopicDto dto) {
        return changeActivityTopic(topicId, dto, null);
    }

    /** Soft-deletes the activity topic, with the same checks as switching it off (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public ActivityTopicResponseDto deleteActivityTopic(final int topicId) {
        return changeActivityTopic(topicId, NO_CHANGES, true);
    }

    /** Restores a soft-deleted activity topic (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public ActivityTopicResponseDto restoreActivityTopic(final int topicId) {
        return changeActivityTopic(topicId, NO_CHANGES, false);
    }

    private ActivityTopicResponseDto changeActivityTopic(final int topicId, final UpdateActivityTopicDto dto, final Boolean deleted) {
        ActivityTopic topic = activityTopicRepository.findById(topicId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        ActivityType activityType = activityTypeRepository.findById(topic.getActivityTypeId()).orElseThrow();
        boolean wasActive = topic.isActive();

        requireSameParent("activity_type_id", topic.getActivityTypeId(), dto.getActivityTypeId());
        if (dto.getName() != null) {
            requireUniqueName(activityTopicRepository.findByActivityTypeIdAndNameIgnoreCase(activityType.getId(), dto.getName().trim()), topicId);
            topic.setName(dto.getName().trim());
        }
        if (dto.getDescription() != null) topic.setDescription(trimToNull(dto.getDescription()));
        if (dto.getSequenceNo() != null) topic.setSequenceNo(dto.getSequenceNo());
        applyStatus(topic, dto.getStatus(), dto.getStatusDescription(), deleted);

        if (isReactivated(wasActive, topic) && !activityType.isActive()) {
            throw ValidationException.field("status", "The activity type is not active.");
        }
        activityTopicRepository.saveAndFlush(topic);
        log.info("[ACTIVITY_TOPIC][Change] activity topic {}: topicId={}, status={}", describeChange(deleted), topicId, topic.getStatus());
        return activityTopicMapper.toDto(topic, activityType.getName());
    }
}

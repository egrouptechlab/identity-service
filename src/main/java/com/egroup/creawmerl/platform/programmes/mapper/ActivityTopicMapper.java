package com.egroup.creawmerl.platform.programmes.mapper;

import com.egroup.creawmerl.platform.programmes.dto.ActivityTopicResponseDto;
import com.egroup.creawmerl.platform.programmes.model.ActivityTopic;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import org.springframework.stereotype.Component;

/** Converts {@code activity_topic} rows to the admin DTO and to a {@code /references} option. */
@Component
public class ActivityTopicMapper {

    public ActivityTopicResponseDto toDto(final ActivityTopic topic, final String activityTypeName) {
        return ActivityTopicResponseDto.builder()
                .id(topic.getId())
                .createdAt(topic.getCreatedAt())
                .updatedAt(topic.getUpdatedAt())
                .status(topic.getStatus())
                .statusDescription(topic.getStatusDescription())
                .deleted(topic.isDeleted())
                .code(topic.getCode())
                .activityTypeId(topic.getActivityTypeId())
                .activityTypeName(activityTypeName)
                .name(topic.getName())
                .description(topic.getDescription())
                .sequenceNo(topic.getSequenceNo())
                .build();
    }

    /** An {@code ACTIVITY_TOPIC} option: ordered by {@code sequence_no}, under its activity type by id (activity codes repeat across pillars). */
    public ReferenceListItemResponseDto toListItemDto(final ActivityTopic topic) {
        return ReferenceListItemResponseDto.builder()
                .id(topic.getId())
                .code(topic.getCode())
                .label(topic.getName())
                .order(topic.getSequenceNo())
                .parentId(topic.getActivityTypeId())
                .active(topic.isActive())
                .build();
    }
}

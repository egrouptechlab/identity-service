package com.egroup.creawmerl.platform.programmes.mapper;

import com.egroup.creawmerl.platform.programmes.dto.ActivityTypeResponseDto;
import com.egroup.creawmerl.platform.programmes.model.ActivityType;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import org.springframework.stereotype.Component;

/** Converts {@code activity_type} rows to the admin DTO and to a {@code /references} option. */
@Component
public class ActivityTypeMapper {

    public ActivityTypeResponseDto toDto(final ActivityType activityType, final String pillarName) {
        return ActivityTypeResponseDto.builder()
                .id(activityType.getId())
                .createdAt(activityType.getCreatedAt())
                .updatedAt(activityType.getUpdatedAt())
                .status(activityType.getStatus())
                .statusDescription(activityType.getStatusDescription())
                .deleted(activityType.isDeleted())
                .code(activityType.getCode())
                .pillarId(activityType.getPillarId())
                .pillarName(pillarName)
                .name(activityType.getName())
                .description(activityType.getDescription())
                .build();
    }

    /** An {@code ACTIVITY_TYPE} option under its pillar. */
    public ReferenceListItemResponseDto toListItemDto(final ActivityType activityType, final int order, final String pillarCode) {
        return ReferenceListItemResponseDto.builder()
                .id(activityType.getId())
                .code(activityType.getCode())
                .label(activityType.getName())
                .order(order)
                .parentCode(pillarCode)
                .active(activityType.isActive())
                .build();
    }
}

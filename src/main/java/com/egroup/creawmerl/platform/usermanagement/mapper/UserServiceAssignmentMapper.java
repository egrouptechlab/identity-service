package com.egroup.creawmerl.platform.usermanagement.mapper;

import com.egroup.creawmerl.platform.usermanagement.dto.UserServiceAssignmentResponseDto;
import com.egroup.creawmerl.platform.usermanagement.model.UserServiceAssignment;
import org.springframework.stereotype.Component;

@Component
public class UserServiceAssignmentMapper {

    public UserServiceAssignmentResponseDto toDto(final UserServiceAssignment row, final String userName, final String pillarName) {
        return UserServiceAssignmentResponseDto.builder()
                .id(row.getId())
                .createdAt(row.getCreatedAt())
                .updatedAt(row.getUpdatedAt())
                .status(row.getStatus())
                .statusDescription(row.getStatusDescription())
                .deleted(row.isDeleted())
                .userId(row.getUserId())
                .pillarId(row.getPillarId())
                .serviceCode(row.getServiceCode())
                .userName(userName)
                .pillarName(pillarName)
                .build();
    }
}

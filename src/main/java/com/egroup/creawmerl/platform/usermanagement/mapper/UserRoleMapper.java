package com.egroup.creawmerl.platform.usermanagement.mapper;

import com.egroup.creawmerl.platform.usermanagement.dto.UserRoleResponseDto;
import com.egroup.creawmerl.platform.usermanagement.model.Role;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import com.egroup.creawmerl.platform.usermanagement.model.UserRole;
import org.springframework.stereotype.Component;

/**
 * Translates role assignments into their API shape, with the contract's {@code <x>_name} fields.
 * The linked user and role are passed in (possibly retired), so a page costs one query per table.
 */
@Component
public class UserRoleMapper {

    public UserRoleResponseDto toDto(final UserRole assignment, final User user, final Role role, final String pillarName) {
        return UserRoleResponseDto.builder()
                .id(assignment.getId())
                .createdAt(assignment.getCreatedAt())
                .updatedAt(assignment.getUpdatedAt())
                .status(assignment.getStatus())
                .statusDescription(assignment.getStatusDescription())
                .deleted(assignment.isDeleted())
                .userId(assignment.getUserId())
                .roleId(assignment.getRoleId())
                .pillarId(assignment.getPillarId())
                .userName(user == null ? null : user.getFullName())
                .roleName(role == null ? null : role.getName())
                .pillarName(assignment.getPillarId() == null ? null : pillarName)
                .build();
    }

}

package com.egroup.creawmerl.platform.usermanagement.mapper;

import com.egroup.creawmerl.platform.usermanagement.dto.RolePermissionResponseDto;
import com.egroup.creawmerl.platform.usermanagement.model.Permission;
import com.egroup.creawmerl.platform.usermanagement.model.Role;
import com.egroup.creawmerl.platform.usermanagement.model.RolePermission;
import org.springframework.stereotype.Component;

/** Translates role-permission grants into their API shape, with role and permission names. */
@Component
public class RolePermissionMapper {

    public RolePermissionResponseDto toDto(final RolePermission grant, final Role role, final Permission permission) {
        return RolePermissionResponseDto.builder()
                .id(grant.getId())
                .createdAt(grant.getCreatedAt())
                .updatedAt(grant.getUpdatedAt())
                .status(grant.getStatus())
                .statusDescription(grant.getStatusDescription())
                .deleted(grant.isDeleted())
                .roleId(grant.getRoleId())
                .permissionId(grant.getPermissionId())
                .roleName(role == null ? null : role.getName())
                .permissionName(permission == null ? null : permission.getName())
                .permissionCode(permission == null ? null : permission.getCode())
                .build();
    }
}

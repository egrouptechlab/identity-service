package com.egroup.creawmerl.platform.usermanagement.mapper;

import com.egroup.creawmerl.platform.usermanagement.dto.PermissionResponseDto;
import com.egroup.creawmerl.platform.usermanagement.model.Permission;
import org.springframework.stereotype.Component;

import java.util.List;

/** Translates {@link Permission} rows into their API shape. */
@Component
public class PermissionMapper {

    public PermissionResponseDto toDto(final Permission permission) {
        return PermissionResponseDto.builder()
                .id(permission.getId())
                .createdAt(permission.getCreatedAt())
                .updatedAt(permission.getUpdatedAt())
                .status(permission.getStatus())
                .statusDescription(permission.getStatusDescription())
                .deleted(permission.isDeleted())
                .code(permission.getCode())
                .module(permission.getModule())
                .name(permission.getName())
                .description(permission.getDescription())
                .build();
    }

    public List<PermissionResponseDto> toDtoList(final List<Permission> permissions) {
        return permissions.stream().map(this::toDto).toList();
    }
}

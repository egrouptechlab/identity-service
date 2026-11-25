package com.egroup.creawmerl.platform.usermanagement.mapper;

import com.egroup.creawmerl.platform.usermanagement.dto.RoleResponseDto;
import com.egroup.creawmerl.platform.usermanagement.model.Role;
import org.springframework.stereotype.Component;

import java.util.List;

/** Translates {@link Role} rows into their API shape. */
@Component
public class RoleMapper {

    public RoleResponseDto toDto(final Role role) {
        return RoleResponseDto.builder()
                .id(role.getId())
                .createdAt(role.getCreatedAt())
                .updatedAt(role.getUpdatedAt())
                .status(role.getStatus())
                .statusDescription(role.getStatusDescription())
                .deleted(role.isDeleted())
                .code(role.getCode())
                .name(role.getName())
                .description(role.getDescription())
                .systemRole(role.isSystemRole())
                .build();
    }

    public List<RoleResponseDto> toDtoList(final List<Role> roles) {
        return roles.stream().map(this::toDto).toList();
    }
}

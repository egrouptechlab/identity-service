package com.egroup.creawmerl.platform.usermanagement.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.util.List;

/** The choices and counts the access screens show: pillars, roles, the permission count and users with several roles ({@code GET /admin/users?catalog=access}). */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AccessCatalogResponseDto(List<PillarOptionResponseDto> pillars, List<RoleResponseDto> roles,
                                       long permissionCount, long multiRoleUsers) {
}

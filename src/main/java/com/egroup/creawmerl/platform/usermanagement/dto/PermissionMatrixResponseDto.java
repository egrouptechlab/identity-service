package com.egroup.creawmerl.platform.usermanagement.dto;

import java.util.List;

/**
 * The role-permission matrix: the roles, the permissions and every grant between them
 * ({@code GET /admin/permissions?catalog=matrix}), for callers with {@code USERS_READ}.
 */
public record PermissionMatrixResponseDto(List<RoleResponseDto> roles, List<PermissionResponseDto> permissions,
                                          List<RolePermissionResponseDto> grants) {
}

package com.egroup.creawmerl.platform.usermanagement.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.util.List;

/**
 * One role, plus its permission grants (retired ones included) when {@code include=permissions}
 * ({@code GET /admin/roles/:id}).
 */
public record RoleDetailResponseDto(@JsonUnwrapped RoleResponseDto role,
                                    @JsonInclude(JsonInclude.Include.NON_NULL) List<RolePermissionResponseDto> permissions) {
}

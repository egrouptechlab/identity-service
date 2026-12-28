package com.stride.identity.platform.accesscontrol;

import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.web.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Creates and edits platform roles, and grants/revokes their permissions, for the roles and
 * permissions editor. Every route requires {@code backoffice.role.manage}; the read-only catalogue used
 * by user management lives separately in {@link com.stride.identity.user.controller.RoleCatalogueController}.
 */
@RestController
@RequestMapping("/roles")
@RequiredArgsConstructor
public class RoleManagementController {
    private final RoleService roleService;

    @PostMapping
    @PreAuthorize(Permissions.CAN_MANAGE_ROLES)
    public ResponseEntity<ApiResponse<RoleCatalogueResponse>> create(@Valid @RequestBody CreateRoleRequest body,
            @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.created(roleService.createRole(body, actor));
    }

    @PatchMapping("/{code}")
    @PreAuthorize(Permissions.CAN_MANAGE_ROLES)
    public ResponseEntity<ApiResponse<RoleCatalogueResponse>> update(@PathVariable String code,
            @Valid @RequestBody UpdateRoleRequest body, @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(roleService.updateRole(code, body, actor));
    }

    @PostMapping("/{code}/permissions")
    @PreAuthorize(Permissions.CAN_MANAGE_ROLES)
    public ResponseEntity<ApiResponse<RoleCatalogueResponse>> grantPermission(@PathVariable String code,
            @Valid @RequestBody GrantPermissionRequest body, @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.created(roleService.grantPermission(code, body.getPermissionCode(), actor));
    }

    @DeleteMapping("/{code}/permissions/{permissionCode}")
    @PreAuthorize(Permissions.CAN_MANAGE_ROLES)
    public ResponseEntity<ApiResponse<RoleCatalogueResponse>> revokePermission(@PathVariable String code,
            @PathVariable String permissionCode, @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(roleService.revokePermission(code, permissionCode, actor));
    }
}

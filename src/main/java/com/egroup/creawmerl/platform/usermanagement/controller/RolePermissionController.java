package com.egroup.creawmerl.platform.usermanagement.controller;

import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.platform.usermanagement.dto.CreateRolePermissionDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateStatusDto;
import com.egroup.creawmerl.platform.usermanagement.service.role.RolePermissionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Grants a permission to a role, or switches a grant off and on again. Grants are read through the
 * matrix at {@code /admin/permissions?catalog=matrix}.
 *
 * <p>Served at {@code /admin/permission-grants} (portal contract, Admin › Permissions).
 */
@RestController
@RequestMapping("/admin/permission-grants")
@RequiredArgsConstructor
public class RolePermissionController {

    private final RolePermissionService rolePermissionService;

    @PostMapping
    public ResponseEntity<ResponseDto> grantPermission(@Valid @RequestBody final CreateRolePermissionDto body) {
        return ResponseUtils.created(rolePermissionService.grantPermission(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateGrant(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateStatusDto body) {
        return ResponseUtils.ok(rolePermissionService.updateGrant(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> deleteGrant(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(rolePermissionService.deleteGrant(id));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ResponseDto> restoreGrant(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(rolePermissionService.restoreGrant(id));
    }
}

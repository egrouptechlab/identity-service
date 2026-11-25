package com.egroup.creawmerl.platform.usermanagement.controller;

import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.platform.usermanagement.dto.CreatePermissionDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdatePermissionDto;
import com.egroup.creawmerl.platform.usermanagement.service.role.PermissionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Manages the permission catalogue and shows the role-permission matrix the admin screens edit.
 * Granting a permission to a role is {@link RolePermissionController}.
 *
 * <p>Served at {@code /admin/permissions}, with the matrix at {@code ?catalog=matrix} (portal
 * contract, Admin › Permissions).
 */
@RestController
@RequestMapping("/admin/permissions")
@RequiredArgsConstructor
public class PermissionController {

    private final PermissionService permissionService;

    @GetMapping
    public ResponseEntity<ResponseDto> listPermissions(@Valid @ModelAttribute final FiltersDto filters) {
        return ResponseUtils.ok(permissionService.listPermissions(filters));
    }

    @GetMapping(params = "catalog=matrix")
    public ResponseEntity<ResponseDto> getMatrix() {
        return ResponseUtils.ok(permissionService.getMatrix());
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createPermission(@Valid @RequestBody final CreatePermissionDto body) {
        return ResponseUtils.created(permissionService.createPermission(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updatePermission(@PathVariable @Positive final int id, @Valid @RequestBody final UpdatePermissionDto body) {
        return ResponseUtils.ok(permissionService.updatePermission(id, body));
    }
}

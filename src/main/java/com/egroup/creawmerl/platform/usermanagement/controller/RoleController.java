package com.egroup.creawmerl.platform.usermanagement.controller;

import com.egroup.creawmerl.shared.dto.FieldErrorDto;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.platform.usermanagement.dto.CreateRoleDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateRoleDto;
import com.egroup.creawmerl.platform.usermanagement.service.role.RoleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Manages roles: the named sets of permissions assigned to users. System roles can't be edited.
 *
 * <p>Served at {@code /admin/roles} (portal contract, Admin › Roles).
 */
@RestController
@RequestMapping("/admin/roles")
@RequiredArgsConstructor
public class RoleController {

    private final RoleService roleService;

    @GetMapping
    public ResponseEntity<ResponseDto> listRoles(@Valid @ModelAttribute final FiltersDto filters) {
        return ResponseUtils.ok(roleService.listRoles(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getRole(@PathVariable @Positive final int id, @RequestParam(required = false) final String include) {
        if (include != null && !include.equals("permissions")) {
            throw new ValidationException(UserMessages.INVALID_INPUT,
                    List.of(new FieldErrorDto("include", FieldErrorDto.INVALID, UserMessages.UNKNOWN_INCLUDE)));
        }
        return ResponseUtils.ok(roleService.getRole(id, include != null));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createRole(@Valid @RequestBody final CreateRoleDto body) {
        return ResponseUtils.created(roleService.createRole(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateRole(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateRoleDto body) {
        return ResponseUtils.ok(roleService.updateRole(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> deleteRole(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(roleService.deleteRole(id));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ResponseDto> restoreRole(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(roleService.restoreRole(id));
    }
}

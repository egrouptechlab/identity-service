package com.egroup.creawmerl.platform.usermanagement.controller;

import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.platform.usermanagement.dto.CreateUserRoleDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateStatusDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UserRoleFiltersDto;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserRoleService;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * Assigns roles to users, for all pillars or one, and switches assignments off and on again.
 *
 * <p>Served at {@code /admin/role-assignments} (portal contract, Admin › Users).
 */
@RestController
@RequestMapping("/admin/role-assignments")
@RequiredArgsConstructor
public class UserRoleController {

    private final UserRoleService userRoleService;

    @GetMapping
    public ResponseEntity<ResponseDto> listAssignments(@Valid @ModelAttribute final UserRoleFiltersDto filters) {
        return ResponseUtils.ok(userRoleService.listAssignments(filters));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> assignRole(@Valid @RequestBody final CreateUserRoleDto body) {
        return ResponseUtils.created(userRoleService.assignRole(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateAssignment(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateStatusDto body) {
        return ResponseUtils.ok(userRoleService.updateAssignment(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> deleteAssignment(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(userRoleService.deleteAssignment(id));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ResponseDto> restoreAssignment(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(userRoleService.restoreAssignment(id));
    }
}

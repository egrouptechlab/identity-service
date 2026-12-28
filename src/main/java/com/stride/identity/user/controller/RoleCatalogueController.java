package com.stride.identity.user.controller;

import com.stride.identity.platform.accesscontrol.Permissions;
import com.stride.identity.platform.accesscontrol.RoleCatalogueResponse;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.web.ApiResponses;
import com.stride.identity.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Returns active platform roles and their permissions to callers who may manage users.
 */
@RestController
@RequestMapping("/roles")
@RequiredArgsConstructor
public class RoleCatalogueController {
    private final UserService users;

    @GetMapping
    @PreAuthorize(Permissions.CAN_MANAGE_USERS)
    public ResponseEntity<ApiResponse<List<RoleCatalogueResponse>>> list() {
        return ApiResponses.ok(users.roleOptions());
    }
}

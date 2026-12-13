package com.stride.identity.staff;

import com.stride.identity.platform.accesscontrol.Permissions;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.web.ApiResponses;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Returns active platform roles and their permissions to callers authorized to manage staff. */
@RestController
@RequestMapping("/roles")
@RequiredArgsConstructor
public class RoleCatalogueController {
    private final StaffService staff;

    @GetMapping
    @PreAuthorize(Permissions.CAN_MANAGE_STAFF)
    public ResponseEntity<ApiResponse<List<RoleCatalogueResponse>>> list() {
        return ApiResponses.ok(staff.roleOptions());
    }
}

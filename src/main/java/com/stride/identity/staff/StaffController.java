package com.stride.identity.staff;

import com.stride.identity.platform.accesscontrol.Permissions;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.dto.PagedResponse;
import com.stride.identity.shared.web.ApiResponses;
import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes paged staff lookup and account, role, status, and channel-access management. Every route
 * requires {@code psp.staff.manage}; self-service access changes are refused by the service.
 */
@RestController
@RequestMapping("/staff")
@RequiredArgsConstructor
public class StaffController {
    private final StaffService staff;

    @GetMapping
    @PreAuthorize(Permissions.CAN_MANAGE_STAFF)
    public ResponseEntity<ApiResponse<PagedResponse<StaffResponse>>> list(
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "25") int pageSize,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String search, @RequestParam(required = false) String status) {
        return ApiResponses.ok(staff.list(StaffListFilter.builder().page(page).pageSize(pageSize).sort(sort)
                .from(from).to(to).search(search).status(status).build()));
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permissions.CAN_MANAGE_STAFF)
    public ResponseEntity<ApiResponse<StaffResponse>> get(@PathVariable long id) { return ApiResponses.ok(staff.get(id)); }

    @PostMapping
    @PreAuthorize(Permissions.CAN_MANAGE_STAFF)
    public ResponseEntity<?> create(@Valid @RequestBody StaffRequests.Create body,
                                    @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.created(staff.create(body, actor));
    }

    @PatchMapping("/{id}")
    @PreAuthorize(Permissions.CAN_MANAGE_STAFF)
    public ResponseEntity<?> update(@PathVariable long id, @Valid @RequestBody StaffRequests.Update body,
                                    @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(staff.update(id, body, actor));
    }

    @PostMapping("/{id}/status")
    @PreAuthorize(Permissions.CAN_MANAGE_STAFF)
    public ResponseEntity<?> status(@PathVariable long id, @Valid @RequestBody StaffRequests.Status body,
                                    @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(staff.changeStatus(id, body, actor));
    }

    @PostMapping("/{id}/roles")
    @PreAuthorize(Permissions.CAN_MANAGE_STAFF)
    public ResponseEntity<?> assignRole(@PathVariable long id, @Valid @RequestBody StaffRequests.Role body,
                                        @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(staff.assignRole(id, body.getRoleCode(), actor));
    }

    @DeleteMapping("/{id}/roles/{roleCode}")
    @PreAuthorize(Permissions.CAN_MANAGE_STAFF)
    public ResponseEntity<?> removeRole(@PathVariable long id, @PathVariable String roleCode,
                                        @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(staff.removeRole(id, roleCode, actor));
    }

    @PostMapping("/{id}/channel-access")
    @PreAuthorize(Permissions.CAN_MANAGE_STAFF)
    public ResponseEntity<?> channel(@PathVariable long id, @Valid @RequestBody StaffRequests.Channel body,
                                     @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(staff.setChannel(id, body, actor));
    }

    @PostMapping("/{id}/reset-credentials")
    @PreAuthorize(Permissions.CAN_MANAGE_STAFF)
    public ResponseEntity<?> resetCredentials(@PathVariable long id,
            @Valid @RequestBody StaffRequests.ResetCredentials body,
            @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(staff.resetCredentials(id, body, actor));
    }
}

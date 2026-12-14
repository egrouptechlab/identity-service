package com.stride.identity.user;

import com.stride.identity.platform.accesscontrol.Permissions;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.dto.PagedResponse;
import com.stride.identity.shared.web.ApiResponses;
import jakarta.validation.Valid;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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
 * Back-office user management: the paged directory, account details, roles, status and channel
 * access. Every route requires {@code psp.staff.manage}; the service refuses changes to the
 * caller's own access.
 */
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService users;

    @GetMapping
    @PreAuthorize(Permissions.CAN_MANAGE_USERS)
    public ResponseEntity<ApiResponse<PagedResponse<UserResponse>>> list(
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "25") int pageSize,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String search, @RequestParam(required = false) String status) {
        return ApiResponses.ok(users.list(UserListFilter.builder().page(page).pageSize(pageSize).sort(sort)
                .from(from).to(to).search(search).status(status).build()));
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permissions.CAN_MANAGE_USERS)
    public ResponseEntity<ApiResponse<UserResponse>> get(@PathVariable long id) {
        return ApiResponses.ok(users.get(id));
    }

    @PostMapping
    @PreAuthorize(Permissions.CAN_MANAGE_USERS)
    public ResponseEntity<ApiResponse<UserResponse>> create(@Valid @RequestBody UserCreateRequest body,
                                                            @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.created(users.create(body, actor));
    }

    @PatchMapping("/{id}")
    @PreAuthorize(Permissions.CAN_MANAGE_USERS)
    public ResponseEntity<ApiResponse<UserResponse>> update(@PathVariable long id, @Valid @RequestBody UserUpdateRequest body,
                                                            @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(users.update(id, body, actor));
    }

    @PostMapping("/{id}/status")
    @PreAuthorize(Permissions.CAN_MANAGE_USERS)
    public ResponseEntity<ApiResponse<UserResponse>> changeStatus(@PathVariable long id, @Valid @RequestBody UserStatusRequest body,
                                                                  @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(users.changeStatus(id, body, actor));
    }

    @PostMapping("/{id}/roles")
    @PreAuthorize(Permissions.CAN_MANAGE_USERS)
    public ResponseEntity<ApiResponse<UserResponse>> assignRole(@PathVariable long id, @Valid @RequestBody UserRoleRequest body,
                                                                @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(users.assignRole(id, body.getRoleCode(), actor));
    }

    @DeleteMapping("/{id}/roles/{roleCode}")
    @PreAuthorize(Permissions.CAN_MANAGE_USERS)
    public ResponseEntity<ApiResponse<UserResponse>> removeRole(@PathVariable long id, @PathVariable String roleCode,
                                                                @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(users.removeRole(id, roleCode, actor));
    }

    @PostMapping("/{id}/channel-access")
    @PreAuthorize(Permissions.CAN_MANAGE_USERS)
    public ResponseEntity<ApiResponse<UserResponse>> setChannelAccess(@PathVariable long id,
                                                                      @Valid @RequestBody UserChannelAccessRequest body,
                                                                      @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(users.setChannelAccess(id, body, actor));
    }

    @PostMapping("/{id}/reset-credentials")
    @PreAuthorize(Permissions.CAN_MANAGE_USERS)
    public ResponseEntity<ApiResponse<UserResponse>> resetCredentials(@PathVariable long id,
                                                                      @Valid @RequestBody UserCredentialsResetRequest body,
                                                                      @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(users.resetCredentials(id, body, actor));
    }
}

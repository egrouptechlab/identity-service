package com.stride.identity.merchant.controller;

import com.stride.identity.merchant.dto.MerchantUserCreateRequest;
import com.stride.identity.merchant.dto.MerchantUserListResponse;
import com.stride.identity.merchant.dto.MerchantUserResponse;
import com.stride.identity.merchant.dto.MerchantUserStatusRequest;
import com.stride.identity.merchant.dto.MerchantUserUpdateRequest;

import com.stride.identity.merchant.service.MerchantUserService;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.platform.accesscontrol.Permissions;
import com.stride.identity.shared.web.ApiResponses;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RestController;

/** A merchant's own portal users (ONB-09). {@code linkId} is the {@code organisation_user} row. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/merchants/{merchantId}/users")
public class MerchantUserController {

    private final MerchantUserService merchantUserService;

    @GetMapping
    @PreAuthorize(Permissions.CAN_VIEW_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantUserListResponse>> list(@PathVariable final long merchantId) {
        return ApiResponses.ok(merchantUserService.list(merchantId));
    }

    @PostMapping
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantUserResponse>> create(@PathVariable final long merchantId,
                                    @AuthenticationPrincipal final AccessSession actor, @Valid @RequestBody final MerchantUserCreateRequest body) {
        return ApiResponses.created(merchantUserService.create(merchantId, body, actor));
    }

    @PatchMapping("/{linkId}")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantUserResponse>> update(@PathVariable final long merchantId, @PathVariable final long linkId,
                                    @AuthenticationPrincipal final AccessSession actor, @Valid @RequestBody final MerchantUserUpdateRequest body) {
        return ApiResponses.ok(merchantUserService.update(merchantId, linkId, body, actor));
    }

    @PostMapping("/{linkId}/status")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantUserResponse>> changeStatus(@PathVariable final long merchantId, @PathVariable final long linkId,
                                          @AuthenticationPrincipal final AccessSession actor, @Valid @RequestBody final MerchantUserStatusRequest body) {
        return ApiResponses.ok(merchantUserService.changeStatus(merchantId, linkId, body, actor));
    }

    @DeleteMapping("/{linkId}")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<Void> remove(@PathVariable final long merchantId, @PathVariable final long linkId,
                                       @AuthenticationPrincipal final AccessSession actor) {
        merchantUserService.remove(merchantId, linkId, actor);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{linkId}/unlock")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantUserResponse>> unlock(@PathVariable final long merchantId, @PathVariable final long linkId,
                                                    @AuthenticationPrincipal final AccessSession actor) {
        return ApiResponses.ok(merchantUserService.unlock(merchantId, linkId, actor));
    }

    @PostMapping("/{linkId}/resend-invitation")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantUserResponse>> resendInvitation(@PathVariable final long merchantId,
                            @PathVariable final long linkId, @AuthenticationPrincipal final AccessSession actor) {
        return ApiResponses.ok(merchantUserService.resendInvitation(merchantId, linkId, actor));
    }

    @PostMapping("/{linkId}/password-change")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantUserResponse>> requirePasswordChange(@PathVariable final long merchantId, @PathVariable final long linkId,
                                                                   @AuthenticationPrincipal final AccessSession actor) {
        return ApiResponses.ok(merchantUserService.requirePasswordChange(merchantId, linkId, actor));
    }
}

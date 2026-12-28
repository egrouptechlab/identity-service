package com.stride.identity.merchant.controller;

import com.stride.identity.merchant.dto.MerchantUserCreateRequest;
import com.stride.identity.merchant.dto.MerchantUserListFilter;
import com.stride.identity.merchant.dto.MerchantUserListResponse;
import com.stride.identity.merchant.dto.MerchantUserStatusRequest;
import com.stride.identity.merchant.dto.MerchantUserUpdateRequest;

import com.stride.identity.merchant.service.MerchantUserService;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.platform.accesscontrol.Permissions;
import com.stride.identity.platform.account.UserChannelAccessRequest;
import com.stride.identity.shared.web.ApiResponses;
import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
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

/** A merchant's own portal users (ONB-09). {@code linkId} is the {@code organisation_user} row. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/merchants/{merchantId}/users")
public class MerchantUserController {

    private final MerchantUserService merchantUserService;

    @GetMapping
    @PreAuthorize(Permissions.CAN_LIST_MERCHANT_USER)
    public ResponseEntity<ApiResponse<MerchantUserListResponse>> list(
            @PathVariable long merchantId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "25") int pageSize,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status) {
        return ApiResponses.ok(merchantUserService.list(merchantId, MerchantUserListFilter.builder()
                .page(page).pageSize(pageSize).from(from).to(to).search(search).status(status).build()));
    }

    @PostMapping
    @PreAuthorize(Permissions.CAN_MANAGE_MERCHANT_USER)
    public ResponseEntity<?> create(@PathVariable long merchantId,
            @AuthenticationPrincipal AccessSession actor, @Valid @RequestBody MerchantUserCreateRequest body) {
        return ApiResponses.created(merchantUserService.create(merchantId, body, actor));
    }

    @PatchMapping("/{linkId}")
    @PreAuthorize(Permissions.CAN_MANAGE_MERCHANT_USER)
    public ResponseEntity<?> update(@PathVariable long merchantId, @PathVariable long linkId,
            @AuthenticationPrincipal AccessSession actor, @Valid @RequestBody MerchantUserUpdateRequest body) {
        return ApiResponses.ok(merchantUserService.update(merchantId, linkId, body, actor));
    }

    @PostMapping("/{linkId}/status")
    @PreAuthorize(Permissions.CAN_MANAGE_MERCHANT_USER)
    public ResponseEntity<?> changeStatus(@PathVariable long merchantId, @PathVariable long linkId,
            @AuthenticationPrincipal AccessSession actor, @Valid @RequestBody MerchantUserStatusRequest body) {
        return ApiResponses.ok(merchantUserService.changeStatus(merchantId, linkId, body, actor));
    }

    @DeleteMapping("/{linkId}")
    @PreAuthorize(Permissions.CAN_MANAGE_MERCHANT_USER)
    public ResponseEntity<?> remove(@PathVariable long merchantId, @PathVariable long linkId,
            @AuthenticationPrincipal AccessSession actor) {
        merchantUserService.remove(merchantId, linkId, actor);
        return ApiResponses.ok(null);
    }

    @PostMapping("/{linkId}/unlock")
    @PreAuthorize(Permissions.CAN_MANAGE_MERCHANT_USER)
    public ResponseEntity<?> unlock(@PathVariable long merchantId, @PathVariable long linkId,
            @AuthenticationPrincipal AccessSession actor, Authentication authentication) {
        return ApiResponses.ok(merchantUserService.unlock(merchantId, linkId, actor, mayChangeSharedAccount(authentication)));
    }

    @PostMapping("/{linkId}/resend-credentials")
    @PreAuthorize(Permissions.CAN_MANAGE_MERCHANT_USER)
    public ResponseEntity<?> resendCredentials(@PathVariable long merchantId,
            @PathVariable long linkId, @AuthenticationPrincipal AccessSession actor,
            Authentication authentication) {
        return ApiResponses.ok(merchantUserService.resendCredentials(merchantId, linkId, actor, mayChangeSharedAccount(authentication)));
    }

    @PostMapping("/{linkId}/password-change")
    @PreAuthorize(Permissions.CAN_MANAGE_MERCHANT_USER)
    public ResponseEntity<?> requirePasswordChange(@PathVariable long merchantId, @PathVariable long linkId,
            @AuthenticationPrincipal AccessSession actor,
            Authentication authentication) {
        return ApiResponses.ok(merchantUserService.requirePasswordChange(merchantId, linkId, actor, mayChangeSharedAccount(authentication)));
    }

    @PostMapping("/{linkId}/portal-access")
    @PreAuthorize(Permissions.CAN_MANAGE_MERCHANT_USER)
    public ResponseEntity<?> setPortalAccess(@PathVariable long merchantId, @PathVariable long linkId,
            @AuthenticationPrincipal AccessSession actor, @Valid @RequestBody UserChannelAccessRequest body,
            Authentication authentication) {
        return ApiResponses.ok(merchantUserService.setPortalAccess(merchantId, linkId, body, actor, mayChangeSharedAccount(authentication)));
    }

    /** Only back-office users with {@code backoffice.merchant.edit} may change the sign-in of an account shared with other merchants. */
    private static boolean mayChangeSharedAccount(Authentication authentication) {
        return Permissions.granted(authentication, Permissions.MERCHANT_EDIT);
    }
}

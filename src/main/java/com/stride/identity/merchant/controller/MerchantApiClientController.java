package com.stride.identity.merchant.controller;

import com.stride.identity.merchant.dto.ApiClientCreateRequest;
import com.stride.identity.merchant.dto.ApiClientListResponse;
import com.stride.identity.merchant.dto.ApiClientResponse;
import com.stride.identity.merchant.dto.ApiClientSecretResponse;
import com.stride.identity.merchant.dto.ApiClientStatusRequest;
import com.stride.identity.merchant.dto.ApiClientUpdateRequest;

import com.stride.identity.merchant.service.MerchantApiClientService;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.platform.accesscontrol.Permissions;
import com.stride.identity.shared.web.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** A merchant's API clients (ONB-10): machine credentials for calling Collection and Payout. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/merchants/{merchantId}/api-clients")
public class MerchantApiClientController {

    private final MerchantApiClientService apiClientService;

    @GetMapping
    @PreAuthorize(Permissions.CAN_VIEW_MERCHANT)
    public ResponseEntity<ApiResponse<ApiClientListResponse>> list(@PathVariable final long merchantId) {
        return ApiResponses.ok(apiClientService.list(merchantId));
    }

    /** The client secret appears in this response only; it is never shown again. */
    @PostMapping
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<ApiClientSecretResponse>> create(@PathVariable final long merchantId,
                                    @AuthenticationPrincipal final AccessSession actor,
                                    @Valid @RequestBody final ApiClientCreateRequest body) {
        return ApiResponses.created(apiClientService.create(merchantId, body, actor));
    }

    @PatchMapping("/{clientId}")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<ApiClientResponse>> update(@PathVariable final long merchantId, @PathVariable final long clientId,
                                    @AuthenticationPrincipal final AccessSession actor,
                                    @Valid @RequestBody final ApiClientUpdateRequest body) {
        return ApiResponses.ok(apiClientService.update(merchantId, clientId, body, actor));
    }

    /** The new secret appears in this response only; it is never shown again. */
    @PostMapping("/{clientId}/rotate")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<ApiClientSecretResponse>> rotate(@PathVariable final long merchantId, @PathVariable final long clientId,
                                    @AuthenticationPrincipal final AccessSession actor) {
        return ApiResponses.ok(apiClientService.rotate(merchantId, clientId, actor));
    }

    @PostMapping("/{clientId}/status")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<ApiClientResponse>> changeStatus(@PathVariable final long merchantId, @PathVariable final long clientId,
                                          @AuthenticationPrincipal final AccessSession actor,
                                          @Valid @RequestBody final ApiClientStatusRequest body) {
        return ApiResponses.ok(apiClientService.changeStatus(merchantId, clientId, body, actor));
    }
}

package com.stride.identity.merchant.controller;

import com.stride.identity.merchant.dto.DocumentFileLinkResponse;
import com.stride.identity.merchant.dto.DocumentReviewRequest;
import com.stride.identity.merchant.dto.DocumentUploadRequest;
import com.stride.identity.merchant.dto.KybCheckRequest;
import com.stride.identity.merchant.service.MerchantCheckService;
import com.stride.identity.merchant.service.MerchantDocumentService;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** KYB documents and checks (ONB-04). Files themselves live in document storage, not here. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/merchants/{merchantId}")
public class MerchantDocumentController {

    private final MerchantDocumentService documentService;
    private final MerchantCheckService checkService;

    /** Registers a file the portal has already uploaded to document storage, by its URL. */
    @PostMapping("/documents")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantProfileResponse>> upload(@PathVariable final long merchantId,
                                    @AuthenticationPrincipal final AccessSession actor,
                                    @Valid @RequestBody final DocumentUploadRequest body) {
        return ApiResponses.created(documentService.upload(merchantId, body, actor));
    }

    @PostMapping("/documents/{documentId}/review")
    @PreAuthorize(Permissions.CAN_REVIEW_KYB)
    public ResponseEntity<ApiResponse<MerchantProfileResponse>> review(@PathVariable final long merchantId, @PathVariable final long documentId,
                                    @AuthenticationPrincipal final AccessSession actor,
                                    @Valid @RequestBody final DocumentReviewRequest body) {
        return ApiResponses.ok(documentService.review(merchantId, documentId, body, actor));
    }

    /** The document's file URL, as the portal registered it. */
    @GetMapping("/documents/{documentId}/file")
    @PreAuthorize(Permissions.CAN_VIEW_MERCHANT)
    public ResponseEntity<ApiResponse<DocumentFileLinkResponse>> fileLink(@PathVariable final long merchantId,
                                                                     @PathVariable final long documentId) {
        return ApiResponses.ok(documentService.fileLink(merchantId, documentId));
    }

    @PostMapping("/checks")
    @PreAuthorize(Permissions.CAN_REVIEW_KYB)
    public ResponseEntity<ApiResponse<MerchantProfileResponse>> recordCheck(@PathVariable final long merchantId,
                                         @AuthenticationPrincipal final AccessSession actor,
                                         @Valid @RequestBody final KybCheckRequest body) {
        return ApiResponses.created(checkService.record(merchantId, body, actor));
    }
}

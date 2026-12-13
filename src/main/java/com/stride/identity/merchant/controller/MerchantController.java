package com.stride.identity.merchant.controller;

import com.stride.identity.merchant.model.MerchantFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.stride.identity.merchant.dto.KybDecisionRequest;
import com.stride.identity.merchant.dto.MerchantBoardResponse;
import com.stride.identity.merchant.dto.MerchantCaptureRequest;
import com.stride.identity.merchant.dto.MerchantListFilter;
import com.stride.identity.merchant.dto.MerchantOptionsResponse;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.dto.MerchantRowResponse;
import com.stride.identity.merchant.service.KybDecisionService;
import com.stride.identity.merchant.service.MerchantCaptureService;
import com.stride.identity.merchant.service.MerchantContactService;
import com.stride.identity.merchant.service.MerchantListService;
import com.stride.identity.merchant.service.MerchantOptionsService;
import com.stride.identity.merchant.service.MerchantProfileService;
import com.stride.identity.merchant.service.MerchantUpdateService;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.dto.PagedResponse;
import com.stride.identity.platform.accesscontrol.Permissions;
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

/** Merchants and KYB: {@code /merchants} (ONB-01, 02, 03, 05). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/merchants")
public class MerchantController {

    private static final String DEFAULT_PAGE_SIZE = "25";

    private final MerchantListService listService;
    private final MerchantOptionsService optionsService;
    private final MerchantProfileService profileService;
    private final MerchantCaptureService captureService;
    private final MerchantUpdateService updateService;
    private final MerchantContactService contactService;
    private final KybDecisionService kybDecisionService;

    @GetMapping
    @PreAuthorize(Permissions.CAN_VIEW_MERCHANT)
    public ResponseEntity<ApiResponse<PagedResponse<MerchantRowResponse>>> list(
            @RequestParam(defaultValue = "1") final int page,
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) final int pageSize,
            @RequestParam(required = false) final String sort,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) final Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) final Instant to,
            @RequestParam(required = false) final String search,
            @RequestParam(required = false) final String stage,
            @RequestParam(name = "kyb_status", required = false) final String kybStatus,
            @RequestParam(name = "country_code", required = false) final String countryCode,
            @RequestParam(required = false) final String status,
            @RequestParam(required = false) final MerchantFeature feature) {
        return ApiResponses.ok(listService.list(MerchantListFilter.builder()
                .page(page).pageSize(pageSize).sort(sort).from(from).to(to).search(search)
                .stage(stage).kybStatus(kybStatus).countryCode(countryCode).status(status).feature(feature)
                .build()));
    }

    @GetMapping("/board")
    @PreAuthorize(Permissions.CAN_VIEW_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantBoardResponse>> board(
            @RequestParam(required = false) final String search,
            @RequestParam(name = "country_code", required = false) final String countryCode) {
        return ApiResponses.ok(listService.board(search, countryCode));
    }

    @GetMapping("/options")
    @PreAuthorize(Permissions.CAN_VIEW_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantOptionsResponse>> options() {
        return ApiResponses.ok(optionsService.options());
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permissions.CAN_VIEW_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantProfileResponse>> profile(@PathVariable final long id) {
        return ApiResponses.ok(profileService.get(id));
    }

    @PostMapping
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantProfileResponse>> create(@AuthenticationPrincipal final AccessSession actor,
                                    @Valid @RequestBody final MerchantCaptureRequest body) {
        return ApiResponses.created(captureService.create(body, actor));
    }

    /** A partial update: read as raw JSON so a field sent as {@code null} can be told from one not sent. */
    @PatchMapping("/{id}")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantProfileResponse>> update(@PathVariable final long id,
                                    @AuthenticationPrincipal final AccessSession actor,
                                    @RequestBody final ObjectNode body) {
        return ApiResponses.ok(updateService.update(id, body, actor));
    }

    @PostMapping("/{id}/addresses")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantProfileResponse>> saveAddress(@PathVariable final long id,
                                         @AuthenticationPrincipal final AccessSession actor,
                                         @Valid @RequestBody final MerchantCaptureRequest.Address body) {
        return ApiResponses.ok(contactService.saveAddress(id, body, actor));
    }

    @PostMapping("/{id}/people")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<ApiResponse<MerchantProfileResponse>> addPerson(@PathVariable final long id,
                                       @AuthenticationPrincipal final AccessSession actor,
                                       @Valid @RequestBody final MerchantCaptureRequest.Person body) {
        return ApiResponses.created(contactService.addPerson(id, body, actor));
    }

    @DeleteMapping("/{id}/people/{linkId}")
    @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)
    public ResponseEntity<Void> removePerson(@PathVariable final long id, @PathVariable final long linkId,
                                             @AuthenticationPrincipal final AccessSession actor) {
        contactService.removePerson(id, linkId, actor);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/kyb")
    @PreAuthorize(Permissions.CAN_APPROVE_KYB)
    public ResponseEntity<ApiResponse<MerchantProfileResponse>> decideKyb(@PathVariable final long id,
                                       @AuthenticationPrincipal final AccessSession actor,
                                       @Valid @RequestBody final KybDecisionRequest body) {
        return ApiResponses.ok(kybDecisionService.decide(id, body, actor));
    }
}

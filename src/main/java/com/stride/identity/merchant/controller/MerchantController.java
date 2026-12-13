package com.stride.identity.merchant.controller;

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
import com.stride.identity.shared.exception.ValidationException;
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

    private static final int MIN_PAGE = 1;
    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;
    private static final String DEFAULT_PAGE_SIZE = "25";
    private static final String DEFAULT_SORT = "created_at:desc";
    private static final String ASCENDING = "asc";
    private static final String DESCENDING = "desc";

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
            @RequestParam(required = false) final String stage,
            @RequestParam(name = "kyb_status", required = false) final String kybStatus,
            @RequestParam(name = "country_code", required = false) final String countryCode,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) final Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) final Instant to,
            @RequestParam(required = false) final String search,
            @RequestParam(defaultValue = "1") final int page,
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) final int pageSize,
            @RequestParam(defaultValue = DEFAULT_SORT) final String sort) {
        validatePage(page, pageSize);
        String[] fieldAndDirection = parseSort(sort);
        MerchantListFilter filter = MerchantListFilter.builder()
                .stage(stage).kybStatus(kybStatus).countryCode(countryCode).from(from).to(to)
                .search(search).page(page).pageSize(pageSize).sortField(fieldAndDirection[0])
                .sortDescending(DESCENDING.equals(fieldAndDirection[1])).build();
        return ApiResponses.ok(listService.list(filter));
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

    private static void validatePage(final int page, final int pageSize) {
        if (page < MIN_PAGE) {
            throw ValidationException.field("page", "Page must be " + MIN_PAGE + " or more.");
        }
        if (pageSize < MIN_PAGE_SIZE || pageSize > MAX_PAGE_SIZE) {
            throw ValidationException.field("pageSize", "Page size must be from " + MIN_PAGE_SIZE + " to " + MAX_PAGE_SIZE + ".");
        }
    }

    /** {@code field:asc} or {@code field:desc}; whether the field is sortable is the service's call. */
    private static String[] parseSort(final String sort) {
        String[] fieldAndDirection = sort.split(":", 2);
        boolean knownDirection = fieldAndDirection.length == 2
                && (ASCENDING.equals(fieldAndDirection[1]) || DESCENDING.equals(fieldAndDirection[1]));
        if (!knownDirection) {
            throw ValidationException.field("sort", "Use field:asc or field:desc.");
        }
        return fieldAndDirection;
    }
}

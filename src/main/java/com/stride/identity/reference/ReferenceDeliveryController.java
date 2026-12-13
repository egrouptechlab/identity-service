package com.stride.identity.reference;

import com.stride.identity.platform.accesscontrol.Permissions;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.web.ApiResponses;
import com.stride.identity.platform.security.AccessSession;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Starts an audited, on-demand delivery of an existing currency or country to configured peer
 * services. Delivery is restricted to callers with the reference-sync permission.
 */
@RestController
@RequestMapping("/identity/reference")
@RequiredArgsConstructor
@Validated
public class ReferenceDeliveryController {
    private final ReferenceDeliveryService delivery;

    @PostMapping("/currencies/{code}/deliver")
    @PreAuthorize(Permissions.CAN_SYNC_REFERENCE)
    public ResponseEntity<ApiResponse<ReferenceDeliveryResult>> deliverCurrency(
            @PathVariable @Pattern(regexp = "[A-Z]{3}") String code,
            @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(delivery.deliverCurrency(code, actor));
    }

    @PostMapping("/countries/{code}/deliver")
    @PreAuthorize(Permissions.CAN_SYNC_REFERENCE)
    public ResponseEntity<ApiResponse<ReferenceDeliveryResult>> deliverCountry(
            @PathVariable @Pattern(regexp = "[A-Z]{2}") String code,
            @AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(delivery.deliverCountry(code, actor));
    }
}

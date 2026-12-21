package com.stride.identity.auth.controller;

import com.stride.identity.auth.dto.CustomerRegistrationRequest;
import com.stride.identity.auth.dto.CustomerRegistrationResponse;
import com.stride.identity.auth.dto.CustomerEmailRequest;
import com.stride.identity.auth.dto.CustomerVerificationRequest;
import com.stride.identity.auth.service.CustomerRegistrationService;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.web.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes customer registration, email verification, and non-disclosing verification resend
 * routes. Enrollment is the authenticated route that adds a customer profile to an existing user.
 */
@RestController
@RequestMapping("/identity/customers")
@RequiredArgsConstructor
public class CustomerRegistrationController {
    private final CustomerRegistrationService registration;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<CustomerRegistrationResponse>> register(
            @RequestBody @Valid CustomerRegistrationRequest request) {
        return ApiResponses.created(registration.register(request));
    }

    @PostMapping("/verify")
    public ResponseEntity<Void> verify(@RequestBody @Valid CustomerVerificationRequest request) {
        registration.verifyEmail(request.getToken());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Void> resend(@RequestBody @Valid CustomerEmailRequest request) {
        registration.resendVerification(request.getEmail());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/enroll")
    public ResponseEntity<ApiResponse<CustomerRegistrationResponse>> enroll(@AuthenticationPrincipal AccessSession actor) {
        return ApiResponses.ok(registration.enroll(actor));
    }
}

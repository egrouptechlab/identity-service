package com.stride.identity.auth.controller;

import com.stride.identity.auth.dto.OtpResendRequest;
import com.stride.identity.auth.dto.OtpVerifyRequest;
import com.stride.identity.auth.dto.TokenPairResponse;
import com.stride.identity.auth.service.SignInChallengeService;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.web.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes the code step of back-office sign-in: verify and resend under {@code /identity/auth/otp}.
 * Both routes are public, like login; the challenge id that login returned ties a request to its account.
 */
@RestController
@RequestMapping("/identity/auth/otp")
@RequiredArgsConstructor
public class SignInCodeController {

    private final SignInChallengeService signInChallenges;

    /** Redeems the code and returns the session; see {@link SignInChallengeService#verifyChallenge}. */
    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<TokenPairResponse>> verify(@RequestBody @Valid OtpVerifyRequest body) {
        return ApiResponses.ok(signInChallenges.verifyChallenge(body.getChallengeId(), body.getCode()));
    }

    /** Sends a new code for an open challenge. */
    @PostMapping("/resend")
    public ResponseEntity<ApiResponse<Void>> resend(@RequestBody @Valid OtpResendRequest body) {
        signInChallenges.resendChallengeCode(body.getChallengeId());
        return ApiResponses.ok(null);
    }
}

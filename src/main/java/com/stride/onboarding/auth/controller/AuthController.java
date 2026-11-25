package com.stride.onboarding.auth.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.onboarding.auth.dto.ChangePasswordRequestDto;
import com.stride.onboarding.auth.dto.IntrospectionSnapshot;
import com.stride.onboarding.auth.dto.LoginRequestDto;
import com.stride.onboarding.auth.dto.RefreshTokenRequestDto;
import com.stride.onboarding.auth.dto.TokenPairResponseDto;
import com.stride.onboarding.auth.service.IntrospectionService;
import com.stride.onboarding.auth.service.PasswordChangeService;
import com.stride.onboarding.auth.service.SessionService;
import com.stride.onboarding.auth.service.SignInService;
import com.stride.onboarding.auth.service.SignedGrantsSigner;
import com.stride.onboarding.shared.dto.AccessSession;
import com.stride.onboarding.shared.dto.ApiResponse;
import com.stride.onboarding.shared.web.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Central Authentication: {@code /identity/auth}. {@code login} and {@code refresh} need no
 * session; every other route needs one (see {@code SecurityConfig}).
 *
 * <p>{@code validate} is called by the gateway and by peer services (Collection, Payout) for an
 * already signed-in request. It answers in headers only — see {@link IdentityHeaders}.</p>
 */
@RestController("onboardingAuthController")
@RequestMapping("/identity/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String ROLE_SEPARATOR = ",";

    private final SignInService signInService;
    private final SessionService sessionService;
    private final IntrospectionService introspectionService;
    private final ObjectMapper objectMapper;
    private final PasswordChangeService passwordChangeService;
    private final SignedGrantsSigner signedGrantsSigner;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<TokenPairResponseDto>> login(@RequestBody @Valid final LoginRequestDto body) {
        return ApiResponses.ok(signInService.login(body.username(), body.password()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<TokenPairResponseDto>> refresh(@RequestBody @Valid final RefreshTokenRequestDto body) {
        return ApiResponses.ok(sessionService.refreshSession(body.refreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody @Valid final RefreshTokenRequestDto body,
                                       @RequestParam(defaultValue = "false") final boolean allDevices) {
        sessionService.logout(currentSession(), body.refreshToken(), allDevices);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@RequestBody @Valid final ChangePasswordRequestDto body) {
        passwordChangeService.change(currentSession(), body);
        return ResponseEntity.noContent().build();
    }

    /**
     * @param audience the peer service the signed grants are for, e.g. {@code psp.collection}
     */
    @PostMapping("/validate")
    public ResponseEntity<Void> validate(@RequestParam final String audience) throws JsonProcessingException {
        AccessSession session = currentSession();
        IntrospectionSnapshot snapshot = introspectionService.snapshotFor(session);
        String signedGrants = signedGrantsSigner.sign(session, audience, snapshot);
        return ResponseEntity.ok()
                .header(IdentityHeaders.USER_ID, String.valueOf(session.principalId()))
                .header(IdentityHeaders.USER_ROLES, String.join(ROLE_SEPARATOR, snapshot.roles()))
                .header(IdentityHeaders.USER_GRANTS, objectMapper.writeValueAsString(snapshot.grants()))
                .header(IdentityHeaders.USER_GRANTS_SIGNED, signedGrants)
                .build();
    }

    private static AccessSession currentSession() {
        return (AccessSession) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}

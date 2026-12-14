package com.stride.identity.auth.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.auth.dto.ChangePasswordRequest;
import com.stride.identity.auth.dto.ClientAccessTokenResponse;
import com.stride.identity.auth.dto.CurrentUserResponse;
import com.stride.identity.auth.dto.ClientCredentialsRequest;
import com.stride.identity.auth.dto.IntrospectionSnapshot;
import com.stride.identity.auth.dto.LoginOutcome;
import com.stride.identity.auth.dto.LoginRequest;
import com.stride.identity.auth.dto.RefreshTokenRequest;
import com.stride.identity.auth.dto.TokenPairResponse;
import com.stride.identity.auth.service.ClientCredentialService;
import com.stride.identity.auth.service.CurrentUserService;
import com.stride.identity.auth.service.IntrospectionService;
import com.stride.identity.auth.service.PasswordChangeService;
import com.stride.identity.auth.service.SessionService;
import com.stride.identity.auth.service.SignInService;
import com.stride.identity.auth.service.SignedGrantsSigner;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.web.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Central Authentication: {@code /identity/auth}. Login, refresh and client-token need no
 * session; every other route needs one (see {@code SecurityConfig}).
 *
 * <p>{@code validate} is called by the gateway and peer services for an
 * already signed-in request. It answers in headers only — see {@link IdentityHeaders}.</p>
 */
@RestController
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
    private final ClientCredentialService clientCredentials;
    private final CurrentUserService currentUsers;

    /** Returns this session's account and live global grants for dashboard navigation. */
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<CurrentUserResponse>> me() {
        return ApiResponses.ok(currentUsers.get(currentSession()));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginOutcome>> login(@RequestBody @Valid final LoginRequest body) {
        return ApiResponses.ok(signInService.login(body.username(), body.password()));
    }

    /** Exchanges a merchant API client's secret for an access token; no refresh token is issued. */
    @PostMapping("/client-token")
    public ResponseEntity<ApiResponse<ClientAccessTokenResponse>> clientToken(
            @RequestBody @Valid final ClientCredentialsRequest body) {
        return ApiResponses.ok(clientCredentials.exchange(body));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<TokenPairResponse>> refresh(@RequestBody @Valid final RefreshTokenRequest body) {
        return ApiResponses.ok(sessionService.refreshSession(body.refreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody @Valid final RefreshTokenRequest body,
                                       @RequestParam(defaultValue = "false") final boolean allDevices) {
        sessionService.logout(currentSession(), body.refreshToken(), allDevices);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/client-logout")
    public ResponseEntity<Void> clientLogout(@RequestParam(defaultValue = "false") final boolean allDevices) {
        sessionService.logoutClient(currentSession(), allDevices);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@RequestBody @Valid final ChangePasswordRequest body) {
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

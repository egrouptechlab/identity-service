package com.stride.identity.auth.controller;

import com.stride.identity.auth.dto.ChangePasswordRequest;
import com.stride.identity.auth.dto.CurrentUserResponse;
import com.stride.identity.auth.dto.LoginOutcome;
import com.stride.identity.auth.dto.LoginRequest;
import com.stride.identity.auth.dto.RefreshTokenRequest;
import com.stride.identity.auth.dto.TokenPairResponse;
import com.stride.identity.auth.service.CurrentUserService;
import com.stride.identity.auth.service.PasswordChangeService;
import com.stride.identity.auth.service.SessionService;
import com.stride.identity.auth.service.SignInService;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.web.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** User sign-in and session lifecycle endpoints under {@code /identity/auth}. */
@RestController
@RequestMapping("/identity/auth")
@RequiredArgsConstructor
public class AuthSessionController {

    private final SignInService signInService;
    private final SessionService sessionService;
    private final PasswordChangeService passwordChangeService;
    private final CurrentUserService currentUsers;

    /** Returns this session's account and live global grants for dashboard navigation. */
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<CurrentUserResponse>> me(@AuthenticationPrincipal final AccessSession session) {
        return ApiResponses.ok(currentUsers.get(session));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginOutcome>> login(@RequestBody @Valid final LoginRequest body) {
        return ApiResponses.ok(signInService.login(body.username(), body.password()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<TokenPairResponse>> refresh(@RequestBody @Valid final RefreshTokenRequest body) {
        return ApiResponses.ok(sessionService.refreshSession(body.refreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal final AccessSession session,
                                       @RequestBody @Valid final RefreshTokenRequest body,
                                       @RequestParam(defaultValue = "false") final boolean allDevices) {
        sessionService.logout(session, body.refreshToken(), allDevices);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal final AccessSession session,
                                               @RequestBody @Valid final ChangePasswordRequest body) {
        passwordChangeService.change(session, body);
        return ResponseEntity.noContent().build();
    }
}

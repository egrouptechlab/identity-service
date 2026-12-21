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

/**
 * Exposes user sign-in and session routes under {@code /identity/auth}: the current user, login,
 * refresh, logout and password change. Login and refresh are public; the other routes require a
 * signed-in user.
 */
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

    /**
     * Checks the password and returns a session, or a code challenge for a back-office account; see
     * {@link SignInService#login}.
     */
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginOutcome>> login(@RequestBody @Valid final LoginRequest loginRequest) {
        return ApiResponses.ok(signInService.login(loginRequest.getUsername(), loginRequest.getPassword()));
    }

    /** Exchanges a refresh token for a new token pair; see {@link SessionService#refreshSession}. */
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<TokenPairResponse>> refresh(@RequestBody @Valid final RefreshTokenRequest body) {
        return ApiResponses.ok(sessionService.refreshSession(body.getRefreshToken()));
    }

    /** Ends the current session, or every session of the user when {@code allDevices} is true. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal final AccessSession session,
                                       @RequestBody @Valid final RefreshTokenRequest body,
                                       @RequestParam(defaultValue = "false") final boolean allDevices) {
        sessionService.logout(session, body.getRefreshToken(), allDevices);
        return ResponseEntity.noContent().build();
    }

    /** Changes the user's password and ends all of their sessions, so every device must sign in again. */
    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal final AccessSession session,
                                               @RequestBody @Valid final ChangePasswordRequest body) {
        passwordChangeService.change(session, body);
        return ResponseEntity.noContent().build();
    }
}

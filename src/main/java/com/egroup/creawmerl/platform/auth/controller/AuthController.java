package com.egroup.creawmerl.platform.auth.controller;

import com.egroup.creawmerl.platform.auth.dto.ClientTokenRequestDto;
import com.egroup.creawmerl.platform.auth.dto.LoginRequestDto;
import com.egroup.creawmerl.platform.auth.dto.LogoutRequestDto;
import com.egroup.creawmerl.platform.auth.dto.OtpResendRequestDto;
import com.egroup.creawmerl.platform.auth.dto.OtpVerifyRequestDto;
import com.egroup.creawmerl.platform.auth.dto.PasswordResetConfirmRequestDto;
import com.egroup.creawmerl.platform.auth.dto.PasswordResetRequestDto;
import com.egroup.creawmerl.platform.auth.dto.PasswordResetVerifyRequestDto;
import com.egroup.creawmerl.platform.auth.dto.RefreshTokenRequestDto;
import com.egroup.creawmerl.platform.auth.service.ClientSignInService;
import com.egroup.creawmerl.platform.auth.service.PasswordResetService;
import com.egroup.creawmerl.platform.auth.service.SessionService;
import com.egroup.creawmerl.platform.auth.service.SignInService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The {@code /auth/*} routes, shared unchanged by the portal and the field app (portal contract,
 * Authentication). Thin: validates the body and calls the services.
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class
AuthController {

    private final SignInService signInService;
    private final SessionService sessionService;
    private final PasswordResetService passwordResetService;
    private final ClientSignInService clientSignInService;

    @PostMapping("/login")
    public ResponseEntity<ResponseDto> login(@Valid @RequestBody final LoginRequestDto body) {
        return ResponseUtils.ok(signInService.login(body.username(), body.password()));
    }

    @PostMapping("/otp/verify")
    public ResponseEntity<ResponseDto> verifyOtp(@Valid @RequestBody final OtpVerifyRequestDto body) {
        return ResponseUtils.ok(signInService.verifyCode(body.challengeId(), body.code()));
    }

    @PostMapping("/otp/resend")
    public ResponseEntity<ResponseDto> resendOtp(@Valid @RequestBody final OtpResendRequestDto body) {
        signInService.resendCode(body.challengeId());
        return ResponseUtils.ok(null);
    }

    /** Third-party systems: a client key and secret, no code step, the same token pair as {@code /auth/otp/verify}. */
    @PostMapping("/client-token")
    public ResponseEntity<ResponseDto> clientToken(@Valid @RequestBody final ClientTokenRequestDto body) {
        return ResponseUtils.ok(clientSignInService.signIn(body.clientKey(), body.clientSecret()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ResponseDto> refresh(@Valid @RequestBody final RefreshTokenRequestDto body) {
        return ResponseUtils.ok(sessionService.refreshSession(body.refreshToken()));
    }

    /** Needs a signed-in caller; 200 even if the refresh token is unknown or already revoked. */
    @PostMapping("/logout")
    public ResponseEntity<ResponseDto> logout(@Valid @RequestBody final LogoutRequestDto body) {
        sessionService.logout(CurrentUser.requireSession(), body.refreshToken(), Boolean.TRUE.equals(body.allDevices()));
        return ResponseUtils.ok(null);
    }

    @PostMapping("/password-reset/request")
    public ResponseEntity<ResponseDto> requestReset(@Valid @RequestBody final PasswordResetRequestDto body) {
        return ResponseUtils.ok(passwordResetService.requestReset(body.email()));
    }

    @PostMapping("/password-reset/verify")
    public ResponseEntity<ResponseDto> verifyReset(@Valid @RequestBody final PasswordResetVerifyRequestDto body) {
        passwordResetService.verifyCode(body.email(), body.code());
        return ResponseUtils.ok(null);
    }

    @PostMapping("/password-reset/confirm")
    public ResponseEntity<ResponseDto> confirmReset(@Valid @RequestBody final PasswordResetConfirmRequestDto body) {
        passwordResetService.confirmReset(body.email(), body.code(), body.newPassword());
        return ResponseUtils.ok(null);
    }
}

package com.stride.identity.auth.controller;

import com.stride.identity.auth.dto.ClientAccessTokenResponse;
import com.stride.identity.auth.dto.ClientCredentialsRequest;
import com.stride.identity.auth.service.ClientCredentialService;
import com.stride.identity.auth.service.SessionService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes API-client sign-in and logout under {@code /identity/auth}. The credential exchange is
 * public; logout requires the API client's own access token.
 */
@RestController
@RequestMapping("/identity/auth")
@RequiredArgsConstructor
public class ApiClientAuthController {

    private final ClientCredentialService clientCredentials;
    private final SessionService sessionService;

    /** Exchanges a merchant API client's secret for an access token; no refresh token is issued. */
    @PostMapping("/client-token")
    public ResponseEntity<ApiResponse<ClientAccessTokenResponse>> clientToken(
            @RequestBody @Valid final ClientCredentialsRequest body) {
        return ApiResponses.ok(clientCredentials.exchange(body));
    }

    /** Ends the current client session, or every session of the API client when {@code allDevices} is true. */
    @PostMapping("/client-logout")
    public ResponseEntity<Void> clientLogout(@AuthenticationPrincipal final AccessSession session,
                                             @RequestParam(defaultValue = "false") final boolean allDevices) {
        sessionService.logoutClient(session, allDevices);
        return ResponseEntity.noContent().build();
    }
}

package com.stride.identity.auth.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.auth.dto.IntrospectionSnapshot;
import com.stride.identity.auth.service.IntrospectionService;
import com.stride.identity.auth.service.SignedGrantsSigner;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.util.IdentityHeaders;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes access-token validation for peer services under {@code /identity/auth/validate}. The
 * authenticated identity and its signed grants are returned in response headers, with no body.
 */
@RestController
@RequestMapping("/identity/auth")
@RequiredArgsConstructor
public class TokenValidationController {

    private static final String ROLE_SEPARATOR = ",";

    private final IntrospectionService introspectionService;
    private final ObjectMapper objectMapper;
    private final SignedGrantsSigner signedGrantsSigner;

    /**
     * Returns the caller's id, roles and grants in headers, with a copy of the grants signed for one peer service.
     *
     * @param audience the peer service the signed grants are for, e.g. {@code psp.collection}
     */
    @PostMapping("/validate")
    public ResponseEntity<Void> validate(@AuthenticationPrincipal final AccessSession session, @RequestParam final String audience) throws JsonProcessingException {
        IntrospectionSnapshot snapshot = introspectionService.snapshotFor(session);
        String signedGrants = signedGrantsSigner.sign(session, audience, snapshot);
        return ResponseEntity.ok()
                .header(IdentityHeaders.USER_ID, String.valueOf(session.getPrincipalId()))
                .header(IdentityHeaders.USER_ROLES, String.join(ROLE_SEPARATOR, snapshot.getRoles()))
                .header(IdentityHeaders.USER_GRANTS, objectMapper.writeValueAsString(snapshot.getGrants()))
                .header(IdentityHeaders.USER_GRANTS_SIGNED, signedGrants)
                .build();
    }
}

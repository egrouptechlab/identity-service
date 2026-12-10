package com.stride.identity.auth.controller;

import com.stride.identity.auth.service.SignedGrantsSigner;
import com.stride.identity.auth.service.SessionService;
import com.stride.identity.auth.service.SignInService;
import com.stride.identity.auth.service.PasswordChangeService;
import com.stride.identity.auth.service.IntrospectionService;
import com.stride.identity.auth.service.ClientCredentialService;

import com.stride.identity.auth.dto.IntrospectionSnapshot;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.auth.dto.RoleGrant;
import com.stride.identity.auth.dto.UserGrants;
import com.stride.identity.platform.security.AccessSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.List;
import java.util.Set;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AuthValidateSignedGrantsTest {
    @AfterEach void clearContext() { SecurityContextHolder.clearContext(); }

    @Test
    void validateReturnsSignedHeaderForSelectedPeerAudience() throws Exception {
        var introspection = mock(IntrospectionService.class);
        var signer = mock(SignedGrantsSigner.class);
        var session = new AccessSession(AccessSession.PrincipalType.USER, 42L, "family");
        var grants = new UserGrants(12L, List.of(new RoleGrant("MERCHANT_MAKER", 12L)));
        var snapshot = new IntrospectionSnapshot(Set.of("MERCHANT_MAKER"), grants);
        when(introspection.snapshotFor(session)).thenReturn(snapshot);
        when(signer.sign(session, "psp.collection", snapshot)).thenReturn("signed.jwt.value");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(session, null, List.of()));
        var controller = new AuthController(mock(SignInService.class), mock(SessionService.class), introspection,
                new ObjectMapper(), mock(PasswordChangeService.class), signer, mock(ClientCredentialService.class),
                mock(com.stride.identity.platform.account.AccountInvitationService.class));

        var response = controller.validate("psp.collection");

        assertThat(response.getHeaders().getFirst("X-User-Grants-Signed")).isEqualTo("signed.jwt.value");
        assertThat(response.getHeaders().getFirst("X-User-Id")).isEqualTo("42");
        assertThat(response.getHeaders().getFirst("X-User-Grants")).contains("roleGrants");
        verify(signer).sign(session, "psp.collection", snapshot);
    }
}

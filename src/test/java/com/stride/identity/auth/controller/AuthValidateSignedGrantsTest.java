package com.stride.identity.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.auth.model.IntrospectionSnapshot;
import com.stride.identity.auth.model.RoleGrant;
import com.stride.identity.auth.model.UserGrants;
import com.stride.identity.auth.service.IntrospectionService;
import com.stride.identity.auth.service.SignedGrantsSigner;
import com.stride.identity.platform.security.AccessSession;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AuthValidateSignedGrantsTest {
    @Test
    void validateReturnsSignedHeaderForSelectedPeerAudience() throws Exception {
        var introspection = mock(IntrospectionService.class);
        var signer = mock(SignedGrantsSigner.class);
        var session = new AccessSession(AccessSession.PrincipalType.USER, 42L, "family");
        var grants = new UserGrants(12L, List.of(new RoleGrant("MERCHANT_MAKER", 12L)));
        var snapshot = new IntrospectionSnapshot(Set.of("MERCHANT_MAKER"), grants);
        when(introspection.resolveGrants(session)).thenReturn(snapshot);
        when(signer.sign(session, "psp.collection", snapshot)).thenReturn("signed.jwt.value");
        var controller = new TokenValidationController(introspection, new ObjectMapper(), signer);

        var response = controller.validate(session, "psp.collection");

        assertThat(response.getHeaders().getFirst("X-User-Grants-Signed")).isEqualTo("signed.jwt.value");
        assertThat(response.getHeaders().getFirst("X-User-Id")).isEqualTo("42");
        assertThat(response.getHeaders().getFirst("X-User-Grants")).contains("roleGrants");
        verify(signer).sign(session, "psp.collection", snapshot);
    }
}

package com.stride.identity.auth.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.auth.config.SignedGrantsConfig;
import com.stride.identity.auth.dto.IntrospectionSnapshot;
import com.stride.identity.auth.dto.RoleGrant;
import com.stride.identity.auth.dto.UserGrants;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.ValidationException;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SignedGrantsSignerContractTest {
    @Test
    void machineGrantIsSignedForOnePeerAndContainsItsMerchantScope() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var keys = generator.generateKeyPair();
        var config = new SignedGrantsConfig();
        config.setPrivateKey("-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(keys.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----");
        var signer = new SignedGrantsSigner(config, Clock.systemUTC(), new ObjectMapper());
        var session = new AccessSession(AccessSession.PrincipalType.API_CLIENT, 9L, "family");
        var snapshot = new IntrospectionSnapshot(Set.of("MERCHANT_MAKER"),
                new UserGrants(12L, List.of(new RoleGrant("MERCHANT_MAKER", 12L))));

        String signed = signer.sign(session, "psp.collection", snapshot);
        var decoded = NimbusJwtDecoder.withPublicKey((RSAPublicKey) keys.getPublic()).build().decode(signed);

        assertThat(decoded.getSubject()).isEqualTo("API_CLIENT:9");
        assertThat(decoded.getAudience()).containsExactly("psp.collection");
        assertThat(decoded.getClaimAsStringList("roles")).containsExactly("MERCHANT_MAKER");
        assertThat(decoded.<Number>getClaim("organisationId").longValue()).isEqualTo(12L);
        assertThat(decoded.<Number>getClaim("grantSchemaVersion").intValue()).isEqualTo(2);
        assertThat(decoded.<List<Map<String, Object>>>getClaim("roleGrants"))
                .containsExactly(Map.of("role", "MERCHANT_MAKER", "scope", "MERCHANT", "organisationId", 12L));
        assertThatThrownBy(() -> signer.sign(session, "psp.payout.sandbox", snapshot))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void userCanHoldSameFinanceRoleAtGlobalAndMerchantScopes() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var keys = generator.generateKeyPair();
        var config = new SignedGrantsConfig();
        config.setPrivateKey("-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(keys.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----");
        var signer = new SignedGrantsSigner(config, Clock.systemUTC(), new ObjectMapper());
        var session = new AccessSession(AccessSession.PrincipalType.USER, 42L, "family");
        var snapshot = new IntrospectionSnapshot(Set.of("FINANCE_TEAM"),
                new UserGrants(null, List.of(new RoleGrant("FINANCE_TEAM", null),
                        new RoleGrant("FINANCE_TEAM", 81L),
                        new RoleGrant("FINANCE_TEAM", 82L))));

        String signed = signer.sign(session, SignedGrantsSigner.AUDIENCE_FINANCE, snapshot);
        var decoded = NimbusJwtDecoder.withPublicKey((RSAPublicKey) keys.getPublic()).build().decode(signed);

        assertThat(decoded.getSubject()).isEqualTo("USER:42");
        assertThat(decoded.getAudience()).containsExactly("psp.finance");
        assertThat(decoded.getClaimAsStringList("roles")).containsExactly("FINANCE_TEAM");
        assertThat(decoded.<Number>getClaim("grantSchemaVersion").intValue()).isEqualTo(2);
        assertThat(decoded.<List<Map<String, Object>>>getClaim("roleGrants"))
                .containsExactly(
                        Map.of("role", "FINANCE_TEAM", "scope", "GLOBAL"),
                        Map.of("role", "FINANCE_TEAM", "scope", "MERCHANT", "organisationId", 81L),
                        Map.of("role", "FINANCE_TEAM", "scope", "MERCHANT", "organisationId", 82L));
        assertThat((Object) decoded.getClaim("organisationId")).isNull();
    }
}

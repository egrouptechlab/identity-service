package com.stride.onboarding.auth.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.onboarding.auth.config.SignedGrantsConfig;
import com.stride.onboarding.auth.dto.IntrospectionSnapshot;
import com.stride.onboarding.auth.dto.RoleGrant;
import com.stride.onboarding.auth.dto.UserGrants;
import com.stride.onboarding.shared.dto.AccessSession;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;

import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SignedGrantsSignerTest {
    @Test
    void peerDecoderAcceptsSignatureAudienceAndMerchantClaims() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        String pem = "-----BEGIN PRIVATE KEY-----\n" +
                Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(pair.getPrivate().getEncoded()) +
                "\n-----END PRIVATE KEY-----";
        var now = Instant.now();
        var config = new SignedGrantsConfig();
        config.setPrivateKey(pem);
        var signer = new SignedGrantsSigner(config, Clock.fixed(now, ZoneOffset.UTC), new ObjectMapper());
        var session = new AccessSession(AccessSession.PrincipalType.USER, 42L, "family");
        var grants = new UserGrants(12L, List.of(new RoleGrant("MERCHANT_MAKER", 12L)));

        String token = signer.sign(session, "psp.collection", new IntrospectionSnapshot(Set.of("MERCHANT_MAKER"), grants));
        var decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) pair.getPublic()).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(
                new JwtClaimValidator<List<String>>("aud", audiences -> audiences != null && audiences.contains("psp.collection"))));
        var jwt = decoder.decode(token);

        assertThat(jwt.getAudience()).containsExactly("psp.collection");
        assertThat(jwt.getClaimAsString("sub")).isEqualTo("USER:42");
        assertThat(((Number) jwt.getClaims().get("organisationId")).longValue()).isEqualTo(12L);
        assertThat((List<?>) jwt.getClaims().get("roleGrants")).hasSize(1);

        var payoutDecoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) pair.getPublic()).build();
        payoutDecoder.setJwtValidator(JwtValidators.createDefaultWithValidators(
                new JwtClaimValidator<List<String>>("aud", audiences -> audiences != null && audiences.contains("psp.payout"))));
        assertThatThrownBy(() -> payoutDecoder.decode(token)).isInstanceOf(org.springframework.security.oauth2.jwt.JwtException.class);
    }

    @Test
    void missingKeyAndUnsupportedAudienceFailClosed() {
        var signer = new SignedGrantsSigner(new SignedGrantsConfig(), Clock.systemUTC(), new ObjectMapper());
        var session = new AccessSession(AccessSession.PrincipalType.USER, 42L, "family");
        var grants = new UserGrants(null, List.of());

        assertThatThrownBy(() -> signer.sign(session, "psp.collection", new IntrospectionSnapshot(Set.of(), grants)))
                .isInstanceOf(com.stride.onboarding.shared.exception.ServiceUnavailableException.class);
        assertThatThrownBy(() -> signer.sign(session, "attacker", new IntrospectionSnapshot(Set.of(), grants)))
                .isInstanceOf(com.stride.onboarding.shared.exception.ValidationException.class);
    }
}

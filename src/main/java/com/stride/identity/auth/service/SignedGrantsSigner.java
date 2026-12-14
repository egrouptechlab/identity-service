package com.stride.identity.auth.service;

import lombok.experimental.UtilityClass;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.auth.config.SignedGrantsConfig;
import com.stride.identity.auth.dto.IntrospectionSnapshot;
import com.stride.identity.auth.dto.RoleGrant;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.ServiceUnavailableException;
import com.stride.identity.shared.exception.ValidationException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.Signature;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Creates the short-lived, signed "grants" token that Collection, Payout and Finance trust instead of
 * calling this service on every request.
 *
 * <h2>What it is</h2>
 * A standard RS256 JWT: {@code base64url(header) . base64url(claims) . base64url(signature)}.
 * This service signs it with its RSA private key; each peer verifies it with the matching public
 * key (the peer's {@code SignedGrantsVerifier}).
 *
 * <h2>Rules</h2>
 * <ul>
 *     <li>The token is addressed to exactly one peer ({@code aud}); a Payout token is refused by
 *     Collection and the reverse.</li>
 *     <li>It lives for {@link #TOKEN_LIFETIME} only, so a leaked token is useless quickly.</li>
 *     <li>With no private key configured, signing fails with 503: an unsigned token is never sent.</li>
 * </ul>
 *
 * <h2>Claims</h2>
 * Standard: {@code iss}, {@code sub} ({@code USER:42}), {@code aud}, {@code iat}, {@code nbf},
 * {@code exp}, {@code jti}. Stride-specific: {@code roles} (sorted role codes),
 * {@code grantSchemaVersion} (2), {@code roleGrants} ({@code [{role, scope, organisationId?}]},
 * scope {@code GLOBAL} or {@code MERCHANT}) and legacy top-level {@code organisationId} (set
 * only when every merchant grant is for one merchant).
 */
@Component
public class SignedGrantsSigner {

    public static final String AUDIENCE_COLLECTION = "psp.collection";
    public static final String AUDIENCE_PAYOUT = "psp.payout";
    public static final String AUDIENCE_FINANCE = "psp.finance";
    private static final Set<String> ALLOWED_AUDIENCES = Set.of(AUDIENCE_COLLECTION, AUDIENCE_PAYOUT, AUDIENCE_FINANCE);

    static final String ISSUER = "stride-onboarding";
    static final Duration TOKEN_LIFETIME = Duration.ofSeconds(60);

    static final String SCOPE_GLOBAL = "GLOBAL";
    static final String SCOPE_MERCHANT = "MERCHANT";

    private static final String JWT_HEADER_JSON = "{\"alg\":\"RS256\",\"typ\":\"JWT\"}";
    private static final String SIGNATURE_ALGORITHM = "SHA256withRSA";

    /** Claim names, as the peer verifier reads them. */
    @UtilityClass
    static class Claims {
        static final String ISSUER = "iss";
        static final String SUBJECT = "sub";
        static final String AUDIENCE = "aud";
        static final String ISSUED_AT = "iat";
        static final String NOT_BEFORE = "nbf";
        static final String EXPIRES_AT = "exp";
        static final String TOKEN_ID = "jti";
        static final String ROLES = "roles";
        static final String ROLE_GRANTS = "roleGrants";
        static final String GRANT_SCHEMA_VERSION = "grantSchemaVersion";
        static final String ORGANISATION_ID = "organisationId";
        static final String GRANT_ROLE = "role";
        static final String GRANT_SCOPE = "scope";
    }

    /** {@code null} when no key is configured (local development); signing then fails with 503. */
    private final PrivateKey privateKey;
    private final Clock clock;
    private final ObjectMapper objectMapper;

    public SignedGrantsSigner(final SignedGrantsConfig config, final Clock clock, final ObjectMapper objectMapper) {
        this.privateKey = RsaPrivateKeyReader.readOrNull(config.getPrivateKey());
        this.clock = clock;
        this.objectMapper = objectMapper;
    }

    /**
     * @param audience the peer that will receive the token: Collection, Payout or Finance
     * @param snapshot the roles and grants already resolved for {@code session}
     * @return the signed JWT, ready for the {@code X-User-Grants-Signed} header
     * @throws ValidationException         422 for any other audience
     * @throws ServiceUnavailableException 503 when no signing key is configured
     */
    public String sign(final AccessSession session, final String audience, final IntrospectionSnapshot snapshot) {
        requireAllowedAudience(audience);
        PrivateKey signingKey = requireSigningKey();
        Map<String, Object> claims = buildClaims(session, audience, snapshot);
        return createJwt(claims, signingKey);
    }

    private static void requireAllowedAudience(final String audience) {
        if (!ALLOWED_AUDIENCES.contains(audience)) {
            throw ValidationException.field("audience", "Use " + AUDIENCE_COLLECTION + ", "
                    + AUDIENCE_PAYOUT + " or " + AUDIENCE_FINANCE + ".");
        }
    }

    private PrivateKey requireSigningKey() {
        if (privateKey == null) {
            throw new ServiceUnavailableException("Signed grants private key is not configured.", null);
        }
        return privateKey;
    }

    private Map<String, Object> buildClaims(final AccessSession session, final String audience, final IntrospectionSnapshot snapshot) {
        Instant issuedAt = clock.instant();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put(Claims.ISSUER, ISSUER);
        claims.put(Claims.SUBJECT, session.principalKey());
        claims.put(Claims.AUDIENCE, List.of(audience));
        claims.put(Claims.ISSUED_AT, issuedAt.getEpochSecond());
        claims.put(Claims.NOT_BEFORE, issuedAt.getEpochSecond());
        claims.put(Claims.EXPIRES_AT, issuedAt.plus(TOKEN_LIFETIME).getEpochSecond());
        claims.put(Claims.TOKEN_ID, UUID.randomUUID().toString());
        claims.put(Claims.ROLES, snapshot.roles().stream().sorted().toList());
        claims.put(Claims.GRANT_SCHEMA_VERSION, 2);
        claims.put(Claims.ROLE_GRANTS, snapshot.grants().roleGrants().stream().map(SignedGrantsSigner::toPeerGrant).toList());
        claims.put(Claims.ORGANISATION_ID, snapshot.grants().organisationId());
        return claims;
    }

    /** Preserve each assignment's scope and merchant ID so equal role codes remain distinct. */
    private static Map<String, Object> toPeerGrant(final RoleGrant grant) {
        if (grant.organisationId() == null) {
            return Map.of(Claims.GRANT_ROLE, grant.role(), Claims.GRANT_SCOPE, SCOPE_GLOBAL);
        }
        return Map.of(Claims.GRANT_ROLE, grant.role(), Claims.GRANT_SCOPE, SCOPE_MERCHANT,
                Claims.ORGANISATION_ID, grant.organisationId());
    }

    private String createJwt(final Map<String, Object> claims, final PrivateKey signingKey) {
        String headerAndClaims = base64Url(JWT_HEADER_JSON.getBytes(StandardCharsets.UTF_8)) + "." + base64Url(toJsonBytes(claims));
        byte[] signature = rsaSign(headerAndClaims, signingKey);
        return headerAndClaims + "." + base64Url(signature);
    }

    private byte[] toJsonBytes(final Map<String, Object> claims) {
        try {
            return objectMapper.writeValueAsBytes(claims);
        } catch (JsonProcessingException e) {
            throw new ServiceUnavailableException("Could not sign grants.", e);
        }
    }

    private static byte[] rsaSign(final String content, final PrivateKey signingKey) {
        try {
            Signature signer = Signature.getInstance(SIGNATURE_ALGORITHM);
            signer.initSign(signingKey);
            signer.update(content.getBytes(StandardCharsets.US_ASCII));
            return signer.sign();
        } catch (GeneralSecurityException e) {
            throw new ServiceUnavailableException("Could not sign grants.", e);
        }
    }

    private static String base64Url(final byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}

package com.stride.identity.auth.service;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.stride.identity.auth.config.SignedGrantsConfig;
import com.stride.identity.auth.dto.IntrospectionSnapshot;
import com.stride.identity.auth.dto.RoleGrant;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.ServiceUnavailableException;
import com.stride.identity.shared.exception.ValidationException;
import java.security.PrivateKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.experimental.UtilityClass;
import org.springframework.stereotype.Component;

/**
 * Creates the short-lived, signed "grants" token that Collection, Payout and Finance trust instead of
 * calling this service on every request.
 *
 * <h2>What it is</h2>
 * A standard RS256 JWT, built and signed with Nimbus JOSE + JWT using this service's RSA private
 * key; each peer verifies it with the matching public key (the peer's {@code SignedGrantsVerifier}).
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
    private static final JWSHeader HEADER = new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT).build();

    /** Stride-specific claim names, as the peer verifier reads them; the standard ones come from Nimbus. */
    @UtilityClass
    static class Claims {
        static final String ROLES = "roles";
        static final String ROLE_GRANTS = "roleGrants";
        static final String GRANT_SCHEMA_VERSION = "grantSchemaVersion";
        static final String ORGANISATION_ID = "organisationId";
        static final String GRANT_ROLE = "role";
        static final String GRANT_SCOPE = "scope";
    }

    /** {@code null} when no key is configured (local development); signing then fails with 503. */
    private final RSASSASigner rsaSigner;
    private final Clock clock;

    public SignedGrantsSigner(final SignedGrantsConfig config, final Clock clock) {
        PrivateKey privateKey = RsaPrivateKeyReader.readOrNull(config.getPrivateKey());
        this.rsaSigner = privateKey == null ? null : new RSASSASigner(privateKey);
        this.clock = clock;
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
        if (rsaSigner == null) {
            throw new ServiceUnavailableException("Signed grants private key is not configured.", null);
        }
        SignedJWT jwt = new SignedJWT(HEADER, buildClaims(session, audience, snapshot));
        try {
            jwt.sign(rsaSigner);
        } catch (JOSEException e) {
            throw new ServiceUnavailableException("Could not sign grants.", e);
        }
        return jwt.serialize();
    }

    private static void requireAllowedAudience(final String audience) {
        if (!ALLOWED_AUDIENCES.contains(audience)) {
            throw ValidationException.field("audience", "Use " + AUDIENCE_COLLECTION + ", "
                    + AUDIENCE_PAYOUT + " or " + AUDIENCE_FINANCE + ".");
        }
    }

    private JWTClaimsSet buildClaims(final AccessSession session, final String audience, final IntrospectionSnapshot snapshot) {
        Instant issuedAt = clock.instant();
        return new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .subject(session.principalKey())
                .audience(audience)
                .issueTime(Date.from(issuedAt))
                .notBeforeTime(Date.from(issuedAt))
                .expirationTime(Date.from(issuedAt.plus(TOKEN_LIFETIME)))
                .jwtID(UUID.randomUUID().toString())
                .claim(Claims.ROLES, snapshot.roles().stream().sorted().toList())
                .claim(Claims.GRANT_SCHEMA_VERSION, 2)
                .claim(Claims.ROLE_GRANTS, snapshot.grants().roleGrants().stream().map(SignedGrantsSigner::toPeerGrant).toList())
                .claim(Claims.ORGANISATION_ID, snapshot.grants().organisationId())
                .build();
    }

    /** Preserve each assignment's scope and merchant ID so equal role codes remain distinct. */
    private static Map<String, Object> toPeerGrant(final RoleGrant grant) {
        if (grant.organisationId() == null) {
            return Map.of(Claims.GRANT_ROLE, grant.role(), Claims.GRANT_SCOPE, SCOPE_GLOBAL);
        }
        return Map.of(Claims.GRANT_ROLE, grant.role(), Claims.GRANT_SCOPE, SCOPE_MERCHANT,
                Claims.ORGANISATION_ID, grant.organisationId());
    }
}

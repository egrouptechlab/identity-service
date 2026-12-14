package com.stride.identity.auth.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.auth.dto.TokenPairResponse;
import com.stride.identity.auth.dto.ClientAccessTokenResponse;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.shared.exception.UnauthorizedException;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.redis.RedisKeys;
import com.stride.identity.shared.redis.RedisUtil;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.util.Hashing;
import com.stride.identity.shared.util.RandomTokens;
import com.stride.identity.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages opaque-token session families in Redis using hashed tokens. Rotation preserves the
 * original refresh expiry and leaves in-flight access tokens valid until they expire.
 *
 * <p>Concurrent refreshes share an encrypted successor pair during the configured grace period
 * (configured by {@code stride.auth.rotation-grace}). Reuse of a token after its successor is no longer live
 * revokes every session of the user (the signal of a stolen refresh token); revoking a family
 * invalidates every token in that family.</p>
 *
 * <p>User sessions have refresh tokens. API-client sessions have access tokens only.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {

    private static final Duration ROTATION_LOCK_TTL = Duration.ofSeconds(5);
    /**
     * Expiry of an API client's family index, renewed on every exchange. It must outlive the
     * longest client token (merchant API clients are capped at one day), or revoking the client
     * would miss a still-valid token.
     */
    private static final Duration CLIENT_FAMILY_INDEX_TTL = Duration.ofDays(1);
    private static final Duration WAIT_FOR_ROTATION = Duration.ofSeconds(2);
    private static final Duration ROTATION_POLL_INTERVAL = Duration.ofMillis(25);
    private static final int TOKEN_BYTES = 32;

    private final RedisUtil redis;
    private final AuthProperties properties;
    private final Clock clock;
    private final ObjectMapper objectMapper;
    private final UserAccountRepository userAccountRepository;

    /** What a refresh token hash maps to: the user, the family it belongs to, and when the session ends. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record RefreshSession(long userAccountId, String familyId, Instant refreshExpireAt) {
    }

    /** One sign-in's session: the hash of its current refresh token, so revoking the family can delete it. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record SessionFamily(long userAccountId, String refreshHash, Instant refreshExpireAt) {
    }

    /** Opens a new session family for a user who just passed the sign-in check. */
    public TokenPairResponse openSession(final long userAccountId) {
        return issueTokens(userAccountId, UUID.randomUUID().toString(), clock.instant().plus(properties.getRefreshTokenTtl()));
    }

    /** Opens a session for an account that just signed in, flagged when it must still change its password. */
    public TokenPairResponse openSession(final UserAccount account) {
        TokenPairResponse pair = openSession(account.getId());
        return new TokenPairResponse(pair.accessToken(), pair.accessExpireAt(), pair.refreshToken(), pair.refreshExpireAt(),
                account.isPasswordChangeRequired());
    }

    /** Issues a machine token without a refresh token. Its family allows immediate revocation. */
    public ClientAccessTokenResponse openClientSession(final long apiClientId, final Duration lifetime) {
        Instant expiresAt = clock.instant().plus(lifetime);
        String familyId = UUID.randomUUID().toString();
        String accessToken = generateToken();
        redis.set(RedisKeys.sessionFamily(familyId), toJson(new SessionFamily(0L, null, expiresAt)), lifetime);
        redis.set(RedisKeys.accessSession(Hashing.hashSha256(accessToken)),
                toJson(new AccessSession(AccessSession.PrincipalType.API_CLIENT, apiClientId, familyId)), lifetime);
        redis.addToSet(RedisKeys.clientFamilies(apiClientId), familyId, CLIENT_FAMILY_INDEX_TTL);
        return new ClientAccessTokenResponse(accessToken, expiresAt, "Bearer");
    }

    public void revokeAllClientSessions(final long apiClientId) {
        String familiesKey = RedisKeys.clientFamilies(apiClientId);
        redis.members(familiesKey).forEach(this::revokeFamily);
        redis.delete(familiesKey);
    }

    /**
     * Exchanges a refresh token for a new token pair (rotation, grace and reuse rules in the class
     * comment).
     *
     * @throws UnauthorizedException (401) only when the refresh token itself is invalid, expired,
     *                               revoked or reused; Redis failures surface as 5xx
     */
    public TokenPairResponse refreshSession(final String refreshToken) {
        String refreshHash = Hashing.hashSha256(refreshToken);
        // This request's own lock value, so it releases only its own lock.
        String lockOwner = UUID.randomUUID().toString();

        if (!redis.setIfAbsent(RedisKeys.refreshLock(refreshHash), lockOwner, ROTATION_LOCK_TTL)) {
            // Another request is rotating this same token right now: return the pair it issues.
            return waitForRotatedPair(refreshToken, refreshHash).orElseThrow(() -> new UnauthorizedException(UserMessages.SESSION_ENDED));
        }
        try {
            Optional<TokenPairResponse> pairWithinGrace = findRotatedPair(refreshToken, refreshHash);
            if (pairWithinGrace.isPresent()) {
                return requireLiveSuccessor(pairWithinGrace.get());
            }
            return rotate(refreshToken, refreshHash);
        } finally {
            redis.deleteIfEquals(RedisKeys.refreshLock(refreshHash), lockOwner);
        }
    }

    /**
     * The pair a concurrent rotation already issued, only while its successor is still live: after
     * a logout, reset or revocation the old token must not hand back a pair that looks valid but no
     * longer is.
     */
    private TokenPairResponse requireLiveSuccessor(final TokenPairResponse pair) {
        if (redis.get(RedisKeys.refreshSession(Hashing.hashSha256(pair.refreshToken()))) == null) {
            throw new UnauthorizedException(UserMessages.SESSION_ENDED);
        }
        return pair;
    }

    /** Spends the refresh token and issues the next pair in its family. */
    private TokenPairResponse rotate(final String refreshToken, final String refreshHash) {
        RefreshSession session = spendRefreshToken(refreshHash);

        UserAccount account = userAccountRepository.findById(session.userAccountId())
                .filter(UserAccount::canSignIn).orElse(null);
        if (account == null) {
            revokeFamily(session.familyId());
            throw new UnauthorizedException(UserMessages.SESSION_ENDED);
        }
        TokenPairResponse issued = issueTokens(session.userAccountId(), session.familyId(), session.refreshExpireAt());
        TokenPairResponse rotatedPair = new TokenPairResponse(issued.accessToken(), issued.accessExpireAt(),
                issued.refreshToken(), issued.refreshExpireAt(), account.isPasswordChangeRequired());
        Duration untilExpiry = Duration.between(clock.instant(), session.refreshExpireAt());
        redis.set(RedisKeys.rotatedRefresh(refreshHash), RotatedPairCipher.seal(refreshToken, toJson(rotatedPair)), properties.getRotationGrace());
        redis.set(RedisKeys.spentRefresh(refreshHash), String.valueOf(session.userAccountId()), untilExpiry);
        return rotatedPair;
    }

    /**
     * Removes the refresh session in one step and returns it. A token already spent revokes all the
     * user's sessions (reuse means it may be stolen); a missing or expired one is a 401.
     */
    private RefreshSession spendRefreshToken(final String refreshHash) {
        String sessionJson = redis.getAndDelete(RedisKeys.refreshSession(refreshHash));
        RefreshSession session = fromJson(sessionJson, RefreshSession.class).orElse(null);
        if (session == null) {
            revokeIfReused(refreshHash);
            throw new UnauthorizedException(UserMessages.SESSION_ENDED);
        }
        // The key can outlive refreshExpireAt by a few ms (clock drift); a zero or negative TTL
        // would make Redis reject the later writes with a 500.
        if (!session.refreshExpireAt().isAfter(clock.instant())) {
            throw new UnauthorizedException(UserMessages.SESSION_ENDED);
        }
        return session;
    }

    /**
     * Logout: ends the family of the access token used, and the refresh token's family when it
     * belongs to the same user; or every session of the user when {@code allDevices}. Unknown,
     * expired and already-revoked tokens are fine: logout always succeeds.
     */
    public void logout(final AccessSession current, final String refreshToken, final boolean allDevices) {
        if (!current.isUser()) {
            throw new ForbiddenException("User sign-in required.");
        }
        log.info("[AUTH][Logout] signed out: principal={}, allDevices={}", current.principalKey(), allDevices);
        if (allDevices) {
            revokeAllSessions(current.principalId());
            return;
        }
        revokeFamily(current.familyId());

        String sessionJson = redis.get(RedisKeys.refreshSession(Hashing.hashSha256(refreshToken)));
        fromJson(sessionJson, RefreshSession.class)
                .filter(session -> session.userAccountId() == current.principalId())
                .ifPresent(session -> revokeFamily(session.familyId()));
    }

    /** Ends one machine token, or all tokens belonging to the same API client. */
    public void logoutClient(final AccessSession current, final boolean allDevices) {
        if (current.isUser()) {
            throw new ForbiddenException("API client sign-in required.");
        }
        if (allDevices) {
            revokeAllClientSessions(current.principalId());
        } else {
            revokeFamily(current.familyId());
        }
    }

    /** Ends every session of a user: after a password reset, when a user is disabled, and when a refresh token is reused. */
    public void revokeAllSessions(final long userAccountId) {
        String familiesKey = RedisKeys.userFamilies(userAccountId);
        redis.members(familiesKey).forEach(this::revokeFamily);
        redis.delete(familiesKey);
        log.info("[AUTH][Sessions] all sessions revoked: userAccountId={}", userAccountId);
    }

    private void revokeFamily(final String familyId) {
        if (familyId == null) return;
        String familyJson = redis.getAndDelete(RedisKeys.sessionFamily(familyId));
        fromJson(familyJson, SessionFamily.class)
                .filter(family -> family.refreshHash() != null)
                .ifPresent(family -> redis.delete(RedisKeys.refreshSession(family.refreshHash())));
    }

    private TokenPairResponse issueTokens(final long userAccountId, final String familyId, final Instant refreshExpireAt) {
        Instant now = clock.instant();
        Instant accessExpireAt = earlierOf(now.plus(properties.getAccessTokenTtl()), refreshExpireAt);
        Duration refreshTtl = Duration.between(now, refreshExpireAt);

        String accessToken = generateToken();
        String refreshToken = generateToken();
        String refreshHash = Hashing.hashSha256(refreshToken);

        redis.set(RedisKeys.accessSession(Hashing.hashSha256(accessToken)),
                toJson(new AccessSession(AccessSession.PrincipalType.USER, userAccountId, familyId)),
                Duration.between(now, accessExpireAt));
        redis.set(RedisKeys.refreshSession(refreshHash), toJson(new RefreshSession(userAccountId, familyId, refreshExpireAt)), refreshTtl);
        redis.set(RedisKeys.sessionFamily(familyId), toJson(new SessionFamily(userAccountId, refreshHash, refreshExpireAt)), refreshTtl);
        redis.addToSet(RedisKeys.userFamilies(userAccountId), familyId, properties.getRefreshTokenTtl());

        return new TokenPairResponse(accessToken, accessExpireAt, refreshToken, refreshExpireAt);
    }

    private Optional<TokenPairResponse> findRotatedPair(final String refreshToken, final String refreshHash) {
        String sealed = redis.get(RedisKeys.rotatedRefresh(refreshHash));
        if (sealed == null) return Optional.empty();
        String json = RotatedPairCipher.open(refreshToken, sealed);
        if (json == null) {
            log.warn("[AUTH][Refresh] rotated token pair could not be decrypted, refresh refused");
            return Optional.empty();
        }
        return fromJson(json, TokenPairResponse.class);
    }

    private Optional<TokenPairResponse> waitForRotatedPair(final String refreshToken, final String refreshHash) {
        long deadline = System.nanoTime() + WAIT_FOR_ROTATION.toNanos();
        while (System.nanoTime() < deadline) {
            Optional<TokenPairResponse> rotatedPair = findRotatedPair(refreshToken, refreshHash);
            if (rotatedPair.isPresent()) return rotatedPair;
            if (redis.get(RedisKeys.refreshLock(refreshHash)) == null) {
                return findRotatedPair(refreshToken, refreshHash);
            }
            try {
                Thread.sleep(ROTATION_POLL_INTERVAL);
            } catch (InterruptedException e) {
                log.warn("[AUTH][Refresh] interrupted while waiting for a concurrent rotation, refresh refused");
                Thread.currentThread().interrupt();
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    /**
     * A refresh token presented again after it was already spent means either a benign retry, or
     * (once its successor is no longer live, past grace) that the token may have been stolen: the
     * only way to tell them apart from here is that the legitimate holder would have the successor
     * pair, so this path revokes every session of the user outright.
     */
    private void revokeIfReused(final String refreshHash) {
        String userAccountId = redis.get(RedisKeys.spentRefresh(refreshHash));
        if (userAccountId == null) return;
        log.warn("[AUTH][Refresh] rotated refresh token reused after the grace period, revoking all sessions: userAccountId={}", userAccountId);
        revokeAllSessions(Long.parseLong(userAccountId));
    }

    private static Instant earlierOf(final Instant first, final Instant second) {
        return first.isBefore(second) ? first : second;
    }

    private static String generateToken() {
        return RandomTokens.urlSafe(TOKEN_BYTES);
    }

    private String toJson(final Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialise a session value", e);
        }
    }

    private <T> Optional<T> fromJson(final String json, final Class<T> type) {
        if (json == null || json.isBlank() || json.trim().equals("{}")) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(objectMapper.readValue(json, type));
        } catch (JsonProcessingException e) {
            log.error("[AUTH][Session] could not parse stored session JSON: targetType={}", type.getSimpleName());
            return Optional.empty();
        }
    }
}

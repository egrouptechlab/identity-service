package com.stride.identity.auth.service;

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
import com.stride.identity.shared.util.Sha256Hasher;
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

    /**
     * How long the per-token rotation lock ({@code refreshLock:<hash>}) is held. A healthy
     * rotation finishes in milliseconds; this is only a safety ceiling so the lock self-expires if
     * the holding request dies mid-rotation, instead of wedging that token forever.
     */
    private static final Duration ROTATION_LOCK_TTL = Duration.ofSeconds(5);
    /**
     * Expiry of an API client's family index, renewed on every exchange. It must outlive the
     * longest client token (merchant API clients are capped at one day), or revoking the client
     * would miss a still-valid token.
     */
    private static final Duration CLIENT_FAMILY_INDEX_TTL = Duration.ofDays(1);
    /**
     * How long a request that lost the rotation lock ({@link #waitForRotatedPair}) polls for the
     * winner's result before giving up and reporting 401 to its own caller.
     */
    private static final Duration WAIT_FOR_ROTATION = Duration.ofSeconds(2);
    /**
     * Poll spacing within {@link #WAIT_FOR_ROTATION}: frequent enough to feel instant once the
     * winner finishes, not so frequent it hammers Redis.
     */
    private static final Duration ROTATION_POLL_INTERVAL = Duration.ofMillis(25);
    private static final int TOKEN_BYTES = 32;

    private final RedisUtil redis;
    private final AuthProperties properties;
    private final Clock clock;
    private final ObjectMapper objectMapper;
    private final UserAccountRepository userAccountRepository;

    /** Opens a new session family for a user who just passed the sign-in check. */
    public TokenPairResponse openSession(long userAccountId) {
        return issueTokens(userAccountId, UUID.randomUUID().toString(), clock.instant().plus(properties.getRefreshTokenTtl()));
    }

    /** Opens a session for an account that just signed in, flagged when it must still change its password. */
    public TokenPairResponse openSession(UserAccount account) {
        return openSession(account.getId()).toBuilder()
                .passwordChangeRequired(account.isPasswordChangeRequired())
                .build();
    }

    /** Issues a machine token without a refresh token. Its family allows immediate revocation. */
    public ClientAccessTokenResponse openClientSession(long apiClientId, Duration lifetime) {
        Instant expiresAt = clock.instant().plus(lifetime);
        String familyId = UUID.randomUUID().toString();
        String accessToken = generateToken();
        redis.set(RedisKeys.sessionFamily(familyId), RedisUtil.MARKER, lifetime);
        redis.set(RedisKeys.accessSession(Sha256Hasher.hashSha256(accessToken)),
                toJson(new AccessSession(AccessSession.PrincipalType.API_CLIENT, apiClientId, familyId)), lifetime);
        redis.addToSet(RedisKeys.clientFamilies(apiClientId), familyId, CLIENT_FAMILY_INDEX_TTL);
        return new ClientAccessTokenResponse(accessToken, expiresAt, "Bearer");
    }

    public void revokeAllClientSessions(long apiClientId) {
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
    public TokenPairResponse refreshSession(String refreshToken) {
        String refreshHash = Sha256Hasher.hashSha256(refreshToken);
        // This request's own lock value, so it releases only its own lock.
        String lockOwner = UUID.randomUUID().toString();

        // setIfAbsent is atomic in Redis: when two requests race on the same token, exactly one
        // wins this lock. The winner falls through to rotate below; every other request lands here.
        if (!redis.setIfAbsent(RedisKeys.refreshLock(refreshHash), lockOwner, ROTATION_LOCK_TTL)) {
            // Lost the race: another request is rotating this same token right now. Don't also try
            // to rotate (the token is about to be deleted underneath us) - wait for the winner to
            // finish instead, and hand back the exact same new pair it issues.
            return waitForRotatedPair(refreshToken, refreshHash).orElseThrow(() -> new UnauthorizedException(UserMessages.SESSION_ENDED));
        }
        try {
            // Won the lock. First check whether this exact token was already rotated moments ago
            // (e.g. a retried request whose earlier response never arrived) - if so, replay that
            // same successor pair instead of spending the token a second time. Otherwise, rotate.
            Optional<TokenPairResponse> pairWithinGrace = findRotatedPair(refreshToken, refreshHash);
            return pairWithinGrace.map(this::requireLiveSuccessor)
                    .orElseGet(() -> rotate(refreshToken, refreshHash));
        } finally {
            redis.deleteIfEquals(RedisKeys.refreshLock(refreshHash), lockOwner);
        }
    }

    /**
     * The pair a concurrent rotation already issued, only while its successor is still live: after
     * a logout, reset or revocation the old token must not hand back a pair that looks valid but no
     * longer is.
     */
    private TokenPairResponse requireLiveSuccessor(TokenPairResponse pair) {
        if (redis.get(RedisKeys.refreshSession(Sha256Hasher.hashSha256(pair.getRefreshToken()))) == null) {
            throw new UnauthorizedException(UserMessages.SESSION_ENDED);
        }
        return pair;
    }

    /** Spends the refresh token and issues the next pair in its family. */
    private TokenPairResponse rotate(String refreshToken, String refreshHash) {
        RefreshSession session = spendRefreshToken(refreshHash);

        UserAccount account = userAccountRepository.findById(session.getUserAccountId())
                .filter(UserAccount::canSignIn).orElse(null);
        if (account == null) {
            revokeFamily(session.getFamilyId());
            throw new UnauthorizedException(UserMessages.SESSION_ENDED);
        }
        // Same familyId and the original refreshExpireAt carried forward: rotation never starts a
        // new family and never extends the session past its original absolute expiry.
        TokenPairResponse rotatedPair = issueTokens(session.getUserAccountId(), session.getFamilyId(), session.getRefreshExpireAt())
                .toBuilder().passwordChangeRequired(account.isPasswordChangeRequired()).build();
        Duration untilExpiry = Duration.between(clock.instant(), session.getRefreshExpireAt());
        // Stored under the OLD hash so a late duplicate request presenting the old token can still
        // find it, sealed with a key derived from that old token itself so only whoever holds it
        // (in plaintext) can decrypt the pair - Redis never holds the new pair in the clear.
        redis.set(RedisKeys.rotatedRefresh(refreshHash), RotatedPairCipher.seal(refreshToken, toJson(rotatedPair)), properties.getRotationGrace());
        // Marks the old token as spent, for however long it would otherwise still have been valid.
        // Presenting it again after this (once past the short grace window above) is the reuse
        // signal checked in revokeIfReused.
        redis.set(RedisKeys.spentRefresh(refreshHash), String.valueOf(session.getUserAccountId()), untilExpiry);
        return rotatedPair;
    }

    /**
     * Removes the refresh session in one step and returns it. A token already spent revokes all the
     * user's sessions (reuse means it may be stolen); a missing or expired one is a 401.
     */
    private RefreshSession spendRefreshToken(String refreshHash) {
        String sessionJson = redis.getAndDelete(RedisKeys.refreshSession(refreshHash));
        RefreshSession session = fromJson(sessionJson, RefreshSession.class).orElse(null);
        if (session == null) {
            revokeIfReused(refreshHash);
            throw new UnauthorizedException(UserMessages.SESSION_ENDED);
        }
        // The key can outlive refreshExpireAt by a few ms (clock drift); a zero or negative TTL
        // would make Redis reject the later writes with a 500.
        if (!session.getRefreshExpireAt().isAfter(clock.instant())) {
            throw new UnauthorizedException(UserMessages.SESSION_ENDED);
        }
        return session;
    }

    /**
     * Logout: ends the family of the access token used, and the refresh token's family when it
     * belongs to the same user; or every session of the user when {@code allDevices}. Unknown,
     * expired and already-revoked tokens are fine: logout always succeeds.
     */
    public void logout(AccessSession current, String refreshToken, boolean allDevices) {
        if (!current.isUser()) {
            throw new ForbiddenException("User sign-in required.");
        }
        log.info("[AUTH][Logout] signed out: principal={}, allDevices={}", current.principalKey(), allDevices);
        if (allDevices) {
            revokeAllSessions(current.getPrincipalId());
            return;
        }
        revokeFamily(current.getFamilyId());

        String sessionJson = redis.get(RedisKeys.refreshSession(Sha256Hasher.hashSha256(refreshToken)));
        fromJson(sessionJson, RefreshSession.class)
                .filter(session -> session.getUserAccountId() == current.getPrincipalId())
                .ifPresent(session -> revokeFamily(session.getFamilyId()));
    }

    /** Ends one machine token, or all tokens belonging to the same API client. */
    public void logoutClient(AccessSession current, boolean allDevices) {
        if (current.isUser()) {
            throw new ForbiddenException("API client sign-in required.");
        }
        if (allDevices) {
            revokeAllClientSessions(current.getPrincipalId());
        } else {
            revokeFamily(current.getFamilyId());
        }
    }

    /** Ends every session of a user: after a password reset, when a user is disabled, and when a refresh token is reused. */
    public void revokeAllSessions(long userAccountId) {
        String familiesKey = RedisKeys.userFamilies(userAccountId);
        redis.members(familiesKey).forEach(this::revokeFamily);
        redis.delete(familiesKey);
        log.info("[AUTH][Sessions] all sessions revoked: userAccountId={}", userAccountId);
    }

    private void revokeFamily(String familyId) {
        if (familyId == null) return;
        String currentRefreshHash = redis.getAndDelete(RedisKeys.sessionFamily(familyId));
        if (currentRefreshHash != null && !RedisUtil.MARKER.equals(currentRefreshHash)) {
            redis.delete(RedisKeys.refreshSession(currentRefreshHash));
        }
    }

    private TokenPairResponse issueTokens(long userAccountId, String familyId, Instant refreshExpireAt) {
        Instant now = clock.instant();
        Instant accessExpireAt = earlierOf(now.plus(properties.getAccessTokenTtl()), refreshExpireAt);
        Duration refreshTtl = Duration.between(now, refreshExpireAt);

        String accessToken = generateToken();
        String refreshToken = generateToken();
        String refreshHash = Sha256Hasher.hashSha256(refreshToken);

        redis.set(RedisKeys.accessSession(Sha256Hasher.hashSha256(accessToken)), toJson(new AccessSession(AccessSession.PrincipalType.USER, userAccountId, familyId)),
                Duration.between(now, accessExpireAt));
        redis.set(RedisKeys.refreshSession(refreshHash), toJson(new RefreshSession(userAccountId, familyId, refreshExpireAt)), refreshTtl);
        redis.set(RedisKeys.sessionFamily(familyId), refreshHash, refreshTtl);
        redis.addToSet(RedisKeys.userFamilies(userAccountId), familyId, properties.getRefreshTokenTtl());

        return TokenPairResponse.builder()
                .accessToken(accessToken)
                .accessExpireAt(accessExpireAt)
                .refreshToken(refreshToken)
                .refreshExpireAt(refreshExpireAt)
                .build();
    }

    private Optional<TokenPairResponse> findRotatedPair(String refreshToken, String refreshHash) {
        String sealed = redis.get(RedisKeys.rotatedRefresh(refreshHash));
        if (sealed == null) return Optional.empty();
        String json = RotatedPairCipher.open(refreshToken, sealed);
        if (json == null) {
            log.warn("[AUTH][Refresh] rotated token pair could not be decrypted, refresh refused");
            return Optional.empty();
        }
        return fromJson(json, TokenPairResponse.class);
    }

    /**
     * Polls for the token pair a concurrent rotation is producing, up to {@link #WAIT_FOR_ROTATION}.
     * Each iteration checks the successor pair itself, then whether the lock has already been
     * released (the winner finished but a last write hadn't landed yet when first checked) - one
     * more read closes that gap. Returns empty, and {@link #refreshSession} reports 401, only if
     * neither shows up before the deadline.
     */
    private Optional<TokenPairResponse> waitForRotatedPair(String refreshToken, String refreshHash) {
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
    private void revokeIfReused(String refreshHash) {
        String userAccountId = redis.get(RedisKeys.spentRefresh(refreshHash));
        if (userAccountId == null) return;
        log.warn("[AUTH][Refresh] rotated refresh token reused after the grace period, revoking all sessions: userAccountId={}", userAccountId);
        revokeAllSessions(Long.parseLong(userAccountId));
    }

    private static Instant earlierOf(Instant first, Instant second) {
        return first.isBefore(second) ? first : second;
    }

    private static String generateToken() {
        return RandomTokens.urlSafe(TOKEN_BYTES);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialise a session value", e);
        }
    }

    private <T> Optional<T> fromJson(String json, Class<T> type) {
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

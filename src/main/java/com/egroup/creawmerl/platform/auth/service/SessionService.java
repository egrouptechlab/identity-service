package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.auth.config.AuthProperties;
import com.egroup.creawmerl.platform.auth.dto.TokenPairResponseDto;
import com.egroup.creawmerl.platform.auth.model.ApiClient;
import com.egroup.creawmerl.platform.auth.repository.ApiClientRepository;
import com.egroup.creawmerl.shared.exception.UnauthorizedException;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.platform.security.AccessSession;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.JsonUtils;
import com.egroup.creawmerl.shared.util.SecureTokenGenerator;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.dto.UserAccount;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserAccountService;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.egroup.creawmerl.platform.auth.service.AuthMetrics.AuthEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages opaque-token session families in Redis using hashed tokens. Rotation preserves the
 * original refresh expiry and leaves in-flight access tokens valid until they expire.
 *
 * <p>Concurrent refreshes share an encrypted successor pair during the configured grace period.
 * Reuse after grace revokes all of the user's sessions; revoking a family invalidates every token
 * in that family.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionService {

    private static final Duration ROTATION_LOCK_TTL = Duration.ofSeconds(5);
    private static final Duration WAIT_FOR_ROTATION = Duration.ofSeconds(2);
    private static final Duration ROTATION_POLL_INTERVAL = Duration.ofMillis(25);

    private final RedisUtil redis;
    private final AuthProperties properties;
    private final Clock clock;
    private final AuthMetrics metrics;
    private final UserAccountService userAccountService;
    private final ApiClientRepository apiClientRepository;

    /**
     * What a refresh token hash maps to: the user, the family it belongs to, when the session ends, and the
     * third-party client it was opened for ({@code null} for a staff sign-in).
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record RefreshSession(Integer userId, String familyId, Instant refreshExpireAt, Integer clientId) {

        RefreshSession(final Integer userId, final String familyId, final Instant refreshExpireAt) {
            this(userId, familyId, refreshExpireAt, null);
        }
    }

    /** One sign-in's session: the hash of its current refresh token, so revoking the family can delete it. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record SessionFamily(Integer userId, String refreshHash, Instant refreshExpireAt) {
    }

    /** Opens a new session family for a user who just passed the sign-in code check. */
    public TokenPairResponseDto openSession(final int userId) {
        return issueTokens(userId, UUID.randomUUID().toString(), clock.instant().plus(properties.refreshTokenTtl()), null);
    }

    /**
     * Opens a new session family for a third-party client that just passed the client key and secret check. Its
     * access and refresh records name the client, so channel routes can tell it from a staff sign-in and a
     * refresh can check the client is still active.
     */
    public TokenPairResponseDto openSession(final int userId, final int clientId) {
        return issueTokens(userId, UUID.randomUUID().toString(), clock.instant().plus(properties.refreshTokenTtl()), clientId);
    }

    /**
     * Exchanges a refresh token for a new token pair (rotation, grace and reuse rules in the class comment).
     *
     * @throws UnauthorizedException (401) only when the refresh token itself is invalid, expired,
     *                               revoked or reused; Redis failures surface as 5xx
     */
    public TokenPairResponseDto refreshSession(final String refreshToken) {
        String refreshHash = Hashing.hashSha256(refreshToken);
        // This request's own lock value, so it releases only its own lock.
        String lockOwner = UUID.randomUUID().toString();

        if (!redis.setIfAbsent(RedisKeys.refreshLock(refreshHash), lockOwner, ROTATION_LOCK_TTL)) {
            // Another request is rotating this same token right now: return the pair it issues.
            return waitForRotatedPair(refreshToken, refreshHash).orElseThrow(() -> new UnauthorizedException(UserMessages.SESSION_ENDED));
        }
        try {
            Optional<TokenPairResponseDto> pairWithinGrace = findRotatedPair(refreshToken, refreshHash);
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
    private TokenPairResponseDto requireLiveSuccessor(final TokenPairResponseDto pair) {
        if (redis.get(RedisKeys.refreshSession(Hashing.hashSha256(pair.refreshToken()))) == null) {
            throw new UnauthorizedException(UserMessages.SESSION_ENDED);
        }
        return pair;
    }

    /**
     * Spends the refresh token and issues the next pair in its family. A disabled user, or a client session
     * whose client is no longer active, ends every session of that user instead.
     */
    private TokenPairResponseDto rotate(final String refreshToken, final String refreshHash) {
        RefreshSession session = spendRefreshToken(refreshHash);
        boolean canSignIn = userAccountService.findById(session.userId()).map(UserAccount::canSignIn).orElse(false);
        boolean clientActive = isClientActive(session.clientId());
        if (!clientActive) {
            log.warn("[AUTH][Refresh] client refresh refused, client inactive: clientId={}", session.clientId());
        }
        if (!canSignIn || !clientActive) {
            revokeAllSessions(session.userId());
            throw new UnauthorizedException(UserMessages.SESSION_ENDED);
        }

        TokenPairResponseDto rotatedPair = issueTokens(session.userId(), session.familyId(), session.refreshExpireAt(), session.clientId());
        Duration untilExpiry = Duration.between(clock.instant(), session.refreshExpireAt());
        redis.set(RedisKeys.rotatedRefresh(refreshHash), RotatedPairCipher.seal(refreshToken, JsonUtils.toJson(rotatedPair)), properties.rotationGrace());
        redis.set(RedisKeys.spentRefresh(refreshHash), String.valueOf(session.userId()), untilExpiry);
        return rotatedPair;
    }

    /**
     * Removes the refresh session in one step and returns it. A token already spent revokes all the
     * user's sessions (reuse means it may be stolen); a missing or expired one is a 401.
     */
    private RefreshSession spendRefreshToken(final String refreshHash) {
        String sessionJson = redis.getAndDelete(RedisKeys.refreshSession(refreshHash));
        RefreshSession session = JsonUtils.fromJson(sessionJson, RefreshSession.class).orElse(null);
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
        log.info("[AUTH][Logout] signed out: userId={}, allDevices={}", current.userId(), allDevices);
        if (allDevices) {
            revokeAllSessions(current.userId());
            return;
        }
        revokeFamily(current.familyId());

        String sessionJson = redis.get(RedisKeys.refreshSession(Hashing.hashSha256(refreshToken)));
        JsonUtils.fromJson(sessionJson, RefreshSession.class)
                .filter(session -> current.userId().equals(session.userId()))
                .ifPresent(session -> revokeFamily(session.familyId()));
    }

    /**
     * Ends every session and open sign-in challenge of a user: after a password reset, when a user
     * is disabled, and when a refresh token is reused.
     */
    public void revokeAllSessions(final int userId) {
        String familiesKey = RedisKeys.userFamilies(userId);
        redis.members(familiesKey).forEach(this::revokeFamily);
        redis.delete(familiesKey);

        String challengesKey = RedisKeys.userChallenges(userId);
        redis.members(challengesKey).forEach(challengeId -> redis.delete(RedisKeys.allChallengeKeys(challengeId)));
        redis.delete(challengesKey);
        log.info("[AUTH][Sessions] all sessions and challenges revoked: userId={}", userId);
    }

    private void revokeFamily(final String familyId) {
        if (familyId == null) return;
        String familyJson = redis.getAndDelete(RedisKeys.sessionFamily(familyId));
        JsonUtils.fromJson(familyJson, SessionFamily.class).ifPresent(family -> {
            redis.delete(RedisKeys.refreshSession(family.refreshHash()));
            redis.removeFromSet(RedisKeys.userFamilies(family.userId()), familyId);
        });
    }

    /** A staff session ({@code clientId} {@code null}) always passes; a client session needs its client still active. */
    private boolean isClientActive(final Integer clientId) {
        return clientId == null || apiClientRepository.findById(clientId).filter(ApiClient::isActive).isPresent();
    }

    private TokenPairResponseDto issueTokens(final int userId, final String familyId, final Instant refreshExpireAt, final Integer clientId) {
        Instant now = clock.instant();
        Instant accessExpireAt = earlierOf(now.plus(properties.accessTokenTtl()), refreshExpireAt);
        Duration refreshTtl = Duration.between(now, refreshExpireAt);

        String accessToken = SecureTokenGenerator.generate();
        String refreshToken = SecureTokenGenerator.generate();
        String refreshHash = Hashing.hashSha256(refreshToken);

        redis.set(RedisKeys.accessSession(Hashing.hashSha256(accessToken)), JsonUtils.toJson(new AccessSession(userId, familyId, clientId)),
                Duration.between(now, accessExpireAt));
        redis.set(RedisKeys.refreshSession(refreshHash), JsonUtils.toJson(new RefreshSession(userId, familyId, refreshExpireAt, clientId)),
                refreshTtl);
        redis.set(RedisKeys.sessionFamily(familyId), JsonUtils.toJson(new SessionFamily(userId, refreshHash, refreshExpireAt)), refreshTtl);
        redis.addToSet(RedisKeys.userFamilies(userId), familyId, properties.refreshTokenTtl());

        return new TokenPairResponseDto(accessToken, accessExpireAt, refreshToken, refreshExpireAt);
    }

    private Optional<TokenPairResponseDto> findRotatedPair(final String refreshToken, final String refreshHash) {
        String sealed = redis.get(RedisKeys.rotatedRefresh(refreshHash));
        if (sealed == null) return Optional.empty();
        String json = RotatedPairCipher.open(refreshToken, sealed);
        if (json == null) {
            log.warn("[AUTH][Refresh] rotated token pair could not be decrypted, refresh refused");
            return Optional.empty();
        }
        return JsonUtils.fromJson(json, TokenPairResponseDto.class);
    }

    private Optional<TokenPairResponseDto> waitForRotatedPair(final String refreshToken, final String refreshHash) {
        long deadline = System.nanoTime() + WAIT_FOR_ROTATION.toNanos();
        while (System.nanoTime() < deadline) {
            Optional<TokenPairResponseDto> rotatedPair = findRotatedPair(refreshToken, refreshHash);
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

    private void revokeIfReused(final String refreshHash) {
        String userId = redis.get(RedisKeys.spentRefresh(refreshHash));
        if (userId == null) return;
        metrics.count(AuthEvent.REFRESH_REUSE);
        log.warn("[AUTH][Refresh] rotated refresh token reused after the grace period, revoking all sessions: userId={}", userId);
        revokeAllSessions(Integer.parseInt(userId));
    }

    private static Instant earlierOf(final Instant first, final Instant second) {
        return first.isBefore(second) ? first : second;
    }
}

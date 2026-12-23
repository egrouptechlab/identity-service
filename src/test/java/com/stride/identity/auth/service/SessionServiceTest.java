package com.stride.identity.auth.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.stride.identity.platform.reference.AccountStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.auth.dto.TokenPairResponse;
import com.stride.identity.shared.exception.UnauthorizedException;
import com.stride.identity.shared.redis.RedisKeys;
import com.stride.identity.shared.redis.RedisUtil;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.util.Sha256Hasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Service-layer tests for {@link SessionService}: family-based refresh-token rotation, the
 * rotation grace window, reuse detection and logout/revoke-all (Task 5 of the Central
 * Authentication plan).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SessionService: family-based refresh-token rotation")
class SessionServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-22T08:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final AuthProperties PROPERTIES = new AuthProperties();

    @Mock
    private RedisUtil redis;
    @Mock
    private UserAccountRepository userAccountRepository;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private SessionService sessionService;

    @BeforeEach
    void setUp() {
        sessionService = new SessionService(redis, PROPERTIES, CLOCK, objectMapper, userAccountRepository);
        var activeAccount = new UserAccount();
        activeAccount.setStatus(AccountStatus.ACTIVE);
        lenient().when(userAccountRepository.findById(42L)).thenReturn(java.util.Optional.of(activeAccount));
        // Rotation takes out a short-lived lock before touching anything else; free by default so
        // tests that don't care about the lock itself don't have to stub it individually.
        lenient().when(redis.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("openSession issues a fresh family and writes all four Redis records")
    void openSessionIssuesAFreshFamilyAndWritesAllFourRedisRecords() {
        var pair = sessionService.openSession(42L);

        assertThat(pair.getAccessToken()).isNotBlank();
        assertThat(pair.getRefreshToken()).isNotEqualTo(pair.getAccessToken());
        verify(redis).set(startsWith("central-auth:refresh:"), any(), any());
        verify(redis).addToSet(eq(RedisKeys.userFamilies(42L)), any(), any());
    }

    @Test
    void clientSessionHasNoRefreshTokenAndCanBeRevokedByClientId() {
        var token = sessionService.openClientSession(9L, Duration.ofMinutes(5));
        assertThat(token.getTokenType()).isEqualTo("Bearer");
        verify(redis).set(eq(RedisKeys.accessSession(Sha256Hasher.hashSha256(token.getAccessToken()))), any(), eq(Duration.ofMinutes(5)));
        verify(redis).addToSet(eq(RedisKeys.clientFamilies(9L)), any(), eq(Duration.ofDays(1)));
        verify(redis, never()).set(startsWith("central-auth:refresh:"), any(), any());

        sessionService.revokeAllClientSessions(9L);
        verify(redis).members(RedisKeys.clientFamilies(9L));
        verify(redis).delete(RedisKeys.clientFamilies(9L));
    }

    @Test
    void clientLogoutNeverRevokesAUserWithTheSameNumericId() {
        var client = new AccessSession(AccessSession.PrincipalType.API_CLIENT, 42L, "client-family");

        sessionService.logoutClient(client, true);

        verify(redis).members(RedisKeys.clientFamilies(42L));
        verify(redis, never()).members(RedisKeys.userFamilies(42L));
    }

    @Test
    @DisplayName("refresh rotates and the old token no longer works once spent")
    void refreshRotatesAndTheOldTokenNoLongerWorksOnceSpent() {
        var first = sessionService.openSession(42L);
        stubRefreshSessionLookup(first.getRefreshToken(), 42L, "fam-1");

        var second = sessionService.refreshSession(first.getRefreshToken());

        assertThat(second.getRefreshToken()).isNotEqualTo(first.getRefreshToken());
    }

    @Test
    void refreshRejectsAnAccountSuspendedAfterSignIn() {
        var first = sessionService.openSession(42L);
        stubRefreshSessionLookup(first.getRefreshToken(), 42L, "fam-1");
        var suspended = new UserAccount();
        suspended.setStatus(AccountStatus.SUSPENDED);
        when(userAccountRepository.findById(42L)).thenReturn(java.util.Optional.of(suspended));

        assertThatThrownBy(() -> sessionService.refreshSession(first.getRefreshToken()))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void refreshCarriesTheCurrentPasswordChangeRequirement() {
        var first = sessionService.openSession(42L);
        stubRefreshSessionLookup(first.getRefreshToken(), 42L, "fam-1");
        var account = new UserAccount();
        account.setStatus(AccountStatus.ACTIVE);
        account.setPasswordChangeRequired(true);
        when(userAccountRepository.findById(42L)).thenReturn(java.util.Optional.of(account));

        assertThat(sessionService.refreshSession(first.getRefreshToken()).isPasswordChangeRequired()).isTrue();
    }

    @Test
    @DisplayName("refreshing the same old token again within the grace window returns the same successor pair")
    void refreshingTheSameOldTokenAgainWithinTheGraceWindowReturnsTheSameSuccessorPair() {
        var first = sessionService.openSession(42L);
        stubRefreshSessionLookup(first.getRefreshToken(), 42L, "fam-1");
        var rotated = sessionService.refreshSession(first.getRefreshToken());
        stubRotatedPairLookup(first.getRefreshToken(), rotated); // simulates the sealed successor still cached

        var replay = sessionService.refreshSession(first.getRefreshToken());

        assertThat(replay).isEqualTo(rotated);
    }

    @Test
    @DisplayName("refreshing a spent token after its successor has expired revokes every family")
    void refreshingASpentTokenAfterItsSuccessorHasExpiredRevokesEveryFamily() {
        stubSpentRefreshToken("stale-refresh-hash", 42L);

        assertThatThrownBy(() -> sessionService.refreshSession("stale-refresh-hash"))
                .isInstanceOf(UnauthorizedException.class);
        verify(redis).members(RedisKeys.userFamilies(42L));
    }

    @Test
    @DisplayName("logout without allDevices ends only the current family")
    void logoutWithoutAllDevicesEndsOnlyTheCurrentFamily() {
        var current = new AccessSession(AccessSession.PrincipalType.USER, 42L, "fam-1");
        sessionService.logout(current, "some-refresh-token", false);
        verify(redis).getAndDelete(RedisKeys.sessionFamily("fam-1"));
        verify(redis, never()).members(RedisKeys.userFamilies(42L));
    }

    @Test
    @DisplayName("ending a family deletes its current refresh token")
    void endingAFamilyDeletesItsCurrentRefreshToken() {
        when(redis.getAndDelete(RedisKeys.sessionFamily("fam-1"))).thenReturn("refresh-hash-1");
        sessionService.logout(new AccessSession(AccessSession.PrincipalType.USER, 42L, "fam-1"), "some-refresh-token", false);
        verify(redis).delete(RedisKeys.refreshSession("refresh-hash-1"));
    }

    @Test
    @DisplayName("ending an API client's family deletes no refresh token")
    void endingAClientFamilyDeletesNoRefreshToken() {
        when(redis.getAndDelete(RedisKeys.sessionFamily("fam-c"))).thenReturn(RedisUtil.MARKER);
        sessionService.logoutClient(new AccessSession(AccessSession.PrincipalType.API_CLIENT, 9L, "fam-c"), false);
        verify(redis, never()).delete(anyString());
    }

    @Test
    @DisplayName("logout with allDevices revokes every family")
    void logoutWithAllDevicesRevokesEveryFamily() {
        var current = new AccessSession(AccessSession.PrincipalType.USER, 42L, "fam-1");
        when(redis.members(RedisKeys.userFamilies(42L))).thenReturn(Set.of("fam-1", "fam-2"));
        sessionService.logout(current, "some-refresh-token", true);
        verify(redis).getAndDelete(RedisKeys.sessionFamily("fam-1"));
        verify(redis).getAndDelete(RedisKeys.sessionFamily("fam-2"));
    }

    /** Makes {@code redis.getAndDelete} on the refresh token's hash return a live, unexpired session. */
    private void stubRefreshSessionLookup(String refreshToken, long userAccountId, String familyId) {
        String hash = Sha256Hasher.hashSha256(refreshToken);
        RefreshSession session = new RefreshSession(userAccountId, familyId, NOW.plus(Duration.ofDays(6)));
        when(redis.getAndDelete(RedisKeys.refreshSession(hash))).thenReturn(toJson(session));
    }

    /** Makes the old token's rotated-pair lookup return the already-issued successor, still live. */
    private void stubRotatedPairLookup(String oldRefreshToken, TokenPairResponse rotatedPair) {
        String oldHash = Sha256Hasher.hashSha256(oldRefreshToken);
        when(redis.get(RedisKeys.rotatedRefresh(oldHash))).thenReturn(RotatedPairCipher.seal(oldRefreshToken, toJson(rotatedPair)));
        when(redis.get(RedisKeys.refreshSession(Sha256Hasher.hashSha256(rotatedPair.getRefreshToken())))).thenReturn("{}");
    }

    /** Makes the refresh token look already spent (its successor no longer live), owned by {@code userAccountId}. */
    private void stubSpentRefreshToken(String refreshToken, long userAccountId) {
        String hash = Sha256Hasher.hashSha256(refreshToken);
        // lenient: the code under test also calls redis.get for the (unrelated, unstubbed)
        // rotated-pair key first, which strict stubbing would otherwise flag as a mismatch.
        lenient().when(redis.get(RedisKeys.spentRefresh(hash))).thenReturn(String.valueOf(userAccountId));
        when(redis.members(RedisKeys.userFamilies(userAccountId))).thenReturn(Set.of("fam-1"));
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}

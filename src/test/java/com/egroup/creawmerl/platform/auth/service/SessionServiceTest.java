package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.auth.dto.TokenPairResponseDto;
import com.egroup.creawmerl.platform.auth.model.ApiClient;
import com.egroup.creawmerl.platform.auth.repository.ApiClientRepository;
import com.egroup.creawmerl.shared.exception.UnauthorizedException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.platform.security.AccessSession;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.JsonUtils;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.egroup.creawmerl.platform.auth.service.AuthTestData.CLOCK;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.NOW;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.PROPERTIES;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.account;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.activeAccount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SessionService: tokens, rotation, reuse and logout (Task 01 §8 item 5)")
class SessionServiceTest {

    private static final String OLD_REFRESH = "old-refresh-token";
    private static final String OLD_HASH = Hashing.hashSha256(OLD_REFRESH);
    private static final Instant SESSION_END = NOW.plus(Duration.ofDays(6));

    @Mock
    private RedisUtil redis;
    @Mock
    private AuthMetrics metrics;
    @Mock
    private UserAccountService userAccountService;
    @Mock
    private ApiClientRepository apiClientRepository;

    private static final int CLIENT_ID = 3;

    private SessionService store;

    @BeforeEach
    void setUp() {
        store = new SessionService(redis, PROPERTIES, CLOCK, metrics, userAccountService, apiClientRepository);
    }

    @Test
    @DisplayName("a new session lasts 30 minutes for access and 7 days for refresh, and only token hashes are stored")
    void openSession() {
        TokenPairResponseDto pair = store.openSession(4);

        assertThat(pair.expireAt()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
        assertThat(pair.refreshExpireAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
        String familyId = familyOf(pair);
        verify(redis).set(RedisKeys.accessSession(Hashing.hashSha256(pair.token())), JsonUtils.toJson(new AccessSession(4, familyId)),
                Duration.ofMinutes(30));
        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> values = ArgumentCaptor.forClass(String.class);
        verify(redis, atLeastOnce()).set(keys.capture(), values.capture(), any());
        assertThat(keys.getAllValues()).contains(RedisKeys.refreshSession(Hashing.hashSha256(pair.refreshToken())));
        assertThat(String.join(" ", keys.getAllValues()) + String.join(" ", values.getAllValues()))
                .doesNotContain(pair.token(), pair.refreshToken());
    }

    @Test
    @DisplayName("an access token never outlives its session")
    void accessCappedBySession() {
        when(redis.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);
        when(redis.getAndDelete(RedisKeys.refreshSession(OLD_HASH))).thenReturn(refreshSession(4, NOW.plus(Duration.ofMinutes(5))));
        when(userAccountService.findById(4)).thenReturn(Optional.of(activeAccount(4)));

        TokenPairResponseDto pair = store.refreshSession(OLD_REFRESH);

        assertThat(pair.expireAt()).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
    }

    private String familyOf(final TokenPairResponseDto pair) {
        ArgumentCaptor<String> value = ArgumentCaptor.forClass(String.class);
        verify(redis).set(eq(RedisKeys.refreshSession(Hashing.hashSha256(pair.refreshToken()))), value.capture(), any());
        return JsonUtils.fromJson(value.getValue(), SessionService.RefreshSession.class).orElseThrow().familyId();
    }

    private static String refreshSession(final int userId, final Instant refreshExpireAt) {
        return JsonUtils.toJson(new SessionService.RefreshSession(userId, "family-1", refreshExpireAt));
    }

    @Nested
    @DisplayName("refresh")
    class Refresh {

        @BeforeEach
        void lockFree() {
            lenient().when(redis.setIfAbsent(eq(RedisKeys.refreshLock(OLD_HASH)), anyString(), eq(Duration.ofSeconds(5)))).thenReturn(true);
        }

        @Test
        @DisplayName("rotates the pair, keeps the original refreshExpireAt, and keeps the successor for the 10-second grace")
        void rotation() {
            when(redis.getAndDelete(RedisKeys.refreshSession(OLD_HASH))).thenReturn(refreshSession(4, SESSION_END));
            when(userAccountService.findById(4)).thenReturn(Optional.of(activeAccount(4)));

            TokenPairResponseDto pair = store.refreshSession(OLD_REFRESH);

            assertThat(pair.refreshExpireAt()).isEqualTo(SESSION_END);
            assertThat(pair.refreshToken()).isNotEqualTo(OLD_REFRESH);
            ArgumentCaptor<String> sealed = ArgumentCaptor.forClass(String.class);
            verify(redis).set(eq(RedisKeys.rotatedRefresh(OLD_HASH)), sealed.capture(), eq(Duration.ofSeconds(10)));
            assertThat(sealed.getValue()).doesNotContain(pair.refreshToken());
            assertThat(RotatedPairCipher.open(OLD_REFRESH, sealed.getValue())).contains(pair.refreshToken());
            verify(redis).set(RedisKeys.spentRefresh(OLD_HASH), "4", Duration.between(NOW, SESSION_END));
            ArgumentCaptor<String> lockOwner = ArgumentCaptor.forClass(String.class);
            verify(redis).setIfAbsent(eq(RedisKeys.refreshLock(OLD_HASH)), lockOwner.capture(), eq(Duration.ofSeconds(5)));
            verify(redis).deleteIfEquals(RedisKeys.refreshLock(OLD_HASH), lockOwner.getValue());
        }

        @Test
        @DisplayName("within the grace period the old token returns the same successor pair")
        void grace() {
            TokenPairResponseDto successor = new TokenPairResponseDto("new-access", NOW, "new-refresh", SESSION_END);
            when(redis.get(RedisKeys.rotatedRefresh(OLD_HASH))).thenReturn(RotatedPairCipher.seal(OLD_REFRESH, JsonUtils.toJson(successor)));
            when(redis.get(RedisKeys.refreshSession(Hashing.hashSha256("new-refresh")))).thenReturn("{}");

            assertThat(store.refreshSession(OLD_REFRESH)).isEqualTo(successor);
            verify(redis, never()).getAndDelete(anyString());
        }

        @Test
        @DisplayName("within the grace period the old token gets nothing once the successor has been logged out")
        void graceAfterLogout() {
            TokenPairResponseDto successor = new TokenPairResponseDto("new-access", NOW, "new-refresh", SESSION_END);
            when(redis.get(RedisKeys.rotatedRefresh(OLD_HASH))).thenReturn(RotatedPairCipher.seal(OLD_REFRESH, JsonUtils.toJson(successor)));

            assertThatThrownBy(() -> store.refreshSession(OLD_REFRESH)).isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("a refresh already running for the same token hands back its pair")
        void concurrent() {
            TokenPairResponseDto successor = new TokenPairResponseDto("new-access", NOW, "new-refresh", SESSION_END);
            when(redis.setIfAbsent(eq(RedisKeys.refreshLock(OLD_HASH)), anyString(), eq(Duration.ofSeconds(5)))).thenReturn(false);
            when(redis.get(RedisKeys.rotatedRefresh(OLD_HASH))).thenReturn(null, RotatedPairCipher.seal(OLD_REFRESH, JsonUtils.toJson(successor)));
            when(redis.get(RedisKeys.refreshLock(OLD_HASH))).thenReturn(RedisUtil.MARKER);

            assertThat(store.refreshSession(OLD_REFRESH)).isEqualTo(successor);
        }

        @Test
        @DisplayName("reuse after the grace period revokes every session of the user and is 401")
        void reuse() {
            lenient().when(redis.get(RedisKeys.spentRefresh(OLD_HASH))).thenReturn("4");
            when(redis.members(RedisKeys.userFamilies(4))).thenReturn(Set.of("family-1"));
            when(redis.members(RedisKeys.userChallenges(4))).thenReturn(Set.of());

            assertThatThrownBy(() -> store.refreshSession(OLD_REFRESH)).isInstanceOf(UnauthorizedException.class);
            verify(redis).getAndDelete(RedisKeys.sessionFamily("family-1"));
            verify(redis).delete(RedisKeys.userFamilies(4));
            verify(metrics).count(AuthMetrics.AuthEvent.REFRESH_REUSE);
        }

        @Test
        @DisplayName("an unknown token is 401 and revokes nothing")
        void unknown() {
            assertThatThrownBy(() -> store.refreshSession(OLD_REFRESH)).isInstanceOf(UnauthorizedException.class);
            verify(redis, never()).members(anyString());
        }

        @Test
        @DisplayName("a session ends 7 days after sign-in, however often it was refreshed")
        void sessionEnd() {
            when(redis.getAndDelete(RedisKeys.refreshSession(OLD_HASH))).thenReturn(refreshSession(4, NOW));

            assertThatThrownBy(() -> store.refreshSession(OLD_REFRESH)).isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("a disabled user's refresh is 401 and ends all their sessions")
        void disabledUser() {
            when(redis.getAndDelete(RedisKeys.refreshSession(OLD_HASH))).thenReturn(refreshSession(4, SESSION_END));
            when(userAccountService.findById(4)).thenReturn(Optional.of(account(4, RecordStatus.INACTIVE.name())));

            assertThatThrownBy(() -> store.refreshSession(OLD_REFRESH)).isInstanceOf(UnauthorizedException.class);
            verify(redis).delete(RedisKeys.userFamilies(4));
        }

        @Test
        @DisplayName("a third-party client's refresh stays a client session")
        void clientRefresh() {
            when(redis.getAndDelete(RedisKeys.refreshSession(OLD_HASH))).thenReturn(clientRefreshSession());
            when(userAccountService.findById(12)).thenReturn(Optional.of(activeAccount(12)));
            when(apiClientRepository.findById(CLIENT_ID)).thenReturn(Optional.of(apiClient(RecordStatus.ACTIVE.name())));

            TokenPairResponseDto pair = store.refreshSession(OLD_REFRESH);

            assertThat(accessSessionOf(pair).clientId()).isEqualTo(CLIENT_ID);
        }

        @Test
        @DisplayName("a disabled client's refresh is 401 and ends its service account's sessions")
        void disabledClient() {
            when(redis.getAndDelete(RedisKeys.refreshSession(OLD_HASH))).thenReturn(clientRefreshSession());
            when(userAccountService.findById(12)).thenReturn(Optional.of(activeAccount(12)));
            when(apiClientRepository.findById(CLIENT_ID)).thenReturn(Optional.of(apiClient(RecordStatus.INACTIVE.name())));

            assertThatThrownBy(() -> store.refreshSession(OLD_REFRESH)).isInstanceOf(UnauthorizedException.class);
            verify(redis).delete(RedisKeys.userFamilies(12));
        }

        private String clientRefreshSession() {
            return JsonUtils.toJson(new SessionService.RefreshSession(12, "family-1", SESSION_END, CLIENT_ID));
        }
    }

    @Test
    @DisplayName("a third-party client's session names the client, so channel routes can tell it from a staff sign-in")
    void openClientSession() {
        TokenPairResponseDto pair = store.openSession(12, CLIENT_ID);

        assertThat(accessSessionOf(pair)).isEqualTo(new AccessSession(12, familyOf(pair), CLIENT_ID));
    }

    private AccessSession accessSessionOf(final TokenPairResponseDto pair) {
        ArgumentCaptor<String> value = ArgumentCaptor.forClass(String.class);
        verify(redis).set(eq(RedisKeys.accessSession(Hashing.hashSha256(pair.token()))), value.capture(), any());
        return JsonUtils.fromJson(value.getValue(), AccessSession.class).orElseThrow();
    }

    private static ApiClient apiClient(final String status) {
        ApiClient client = new ApiClient();
        client.setId(CLIENT_ID);
        client.setUserId(12);
        client.setStatus(status);
        return client;
    }

    @Nested
    @DisplayName("logout and revocation")
    class Logout {

        private String family(final int userId, final String refreshHash) {
            return JsonUtils.toJson(new SessionService.SessionFamily(userId, refreshHash, SESSION_END));
        }

        @Test
        @DisplayName("logout ends the current family and the refresh token's family when it is the same user's")
        void logout() {
            when(redis.getAndDelete(RedisKeys.sessionFamily("family-1"))).thenReturn(family(4, "hash-1"));
            when(redis.get(RedisKeys.refreshSession(OLD_HASH))).thenReturn(JsonUtils.toJson(new SessionService.RefreshSession(4, "family-2", SESSION_END)));
            when(redis.getAndDelete(RedisKeys.sessionFamily("family-2"))).thenReturn(family(4, OLD_HASH));

            store.logout(new AccessSession(4, "family-1"), OLD_REFRESH, false);

            verify(redis).delete(RedisKeys.refreshSession("hash-1"));
            verify(redis).delete(RedisKeys.refreshSession(OLD_HASH));
            verify(redis).removeFromSet(RedisKeys.userFamilies(4), "family-2");
        }

        @Test
        @DisplayName("another user's refresh token is left alone, and unknown tokens are fine")
        void otherUsersToken() {
            when(redis.get(RedisKeys.refreshSession(OLD_HASH))).thenReturn(JsonUtils.toJson(new SessionService.RefreshSession(9, "family-9", SESSION_END)));

            store.logout(new AccessSession(4, "family-1"), OLD_REFRESH, false);

            verify(redis, never()).getAndDelete(RedisKeys.sessionFamily("family-9"));
        }

        @Test
        @DisplayName("allDevices, and a password reset or disabling, end every session and open challenge of the user")
        void revokeAll() {
            when(redis.members(RedisKeys.userFamilies(4))).thenReturn(Set.of("family-1", "family-2"));
            when(redis.members(RedisKeys.userChallenges(4))).thenReturn(Set.of("challenge-1"));

            store.logout(new AccessSession(4, "family-1"), OLD_REFRESH, true);

            List.of("family-1", "family-2").forEach(familyId -> verify(redis).getAndDelete(RedisKeys.sessionFamily(familyId)));
            verify(redis).delete(RedisKeys.allChallengeKeys("challenge-1"));
            verify(redis).delete(RedisKeys.userChallenges(4));
        }
    }
}

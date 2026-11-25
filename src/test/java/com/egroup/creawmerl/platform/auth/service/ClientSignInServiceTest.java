package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.auth.dto.TokenPairResponseDto;
import com.egroup.creawmerl.platform.auth.model.ApiClient;
import com.egroup.creawmerl.platform.auth.repository.ApiClientRepository;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserAccountService;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.RateLimitedException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.Hashing;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Consumer;

import static com.egroup.creawmerl.platform.auth.service.AuthTestData.PROPERTIES;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.account;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.activeAccount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ClientSignInService: third-party sign-in with a client key and secret")
class ClientSignInServiceTest {

    private static final String KEY = "ck_channels";
    private static final String SECRET = "s3cret-from-the-environment";
    private static final String SECRET_HASH = "bcrypt-of-the-secret";
    private static final String RATE_KEY = RedisKeys.clientTokenRate(Hashing.hashSha256(KEY));
    private static final int CLIENT_ID = 3;
    private static final int SERVICE_USER = 12;
    private static final TokenPairResponseDto PAIR = new TokenPairResponseDto("access", Instant.parse("2026-10-25T08:30:00Z"),
            "refresh", Instant.parse("2026-11-01T08:00:00Z"));

    @Mock
    private ApiClientRepository apiClientRepository;
    @Mock
    private UserAccountService userAccountService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RedisUtil redis;
    @Mock
    private SessionService sessionService;

    private ClientSignInService service;

    @BeforeEach
    void setUp() {
        lenient().when(passwordEncoder.encode(anyString())).thenReturn("dummy-hash");
        lenient().when(passwordEncoder.matches(SECRET, SECRET_HASH)).thenReturn(true);
        lenient().when(redis.increment(RATE_KEY, Duration.ofMinutes(1))).thenReturn(1L);
        lenient().when(userAccountService.findById(SERVICE_USER)).thenReturn(Optional.of(activeAccount(SERVICE_USER)));
        lenient().when(sessionService.openSession(SERVICE_USER, CLIENT_ID)).thenReturn(PAIR);
        service = new ClientSignInService(apiClientRepository, userAccountService, passwordEncoder, redis, sessionService, PROPERTIES);
    }

    private void clientIs(final Consumer<ApiClient> change) {
        ApiClient client = new ApiClient();
        client.setId(CLIENT_ID);
        client.setClientKey(KEY);
        client.setSecretHash(SECRET_HASH);
        client.setUserId(SERVICE_USER);
        change.accept(client);
        when(apiClientRepository.findByClientKeyAndDeletedFalse(KEY)).thenReturn(Optional.of(client));
    }

    private void assertRefused(final String key, final String secret) {
        assertThatThrownBy(() -> service.signIn(key, secret)).isInstanceOfSatisfying(ForbiddenException.class,
                e -> assertThat(e.getMessage()).isEqualTo("The client key or secret is wrong."));
        verify(sessionService, never()).openSession(anyInt(), anyInt());
    }

    @Test
    @DisplayName("the right key and secret open a client session and return the same token pair as a staff sign-in, with no code step")
    void signsIn() {
        clientIs(client -> { });

        assertThat(service.signIn(KEY, SECRET)).isEqualTo(PAIR);
        verify(sessionService).openSession(SERVICE_USER, CLIENT_ID);
    }

    @Nested
    @DisplayName("every failure looks the same, so the route doesn't reveal which keys exist")
    class Refusals {

        @Test
        @DisplayName("a wrong secret")
        void wrongSecret() {
            clientIs(client -> { });

            assertRefused(KEY, "guess");
        }

        @Test
        @DisplayName("an unknown key, still checked against a hash so it takes as long")
        void unknownKey() {
            when(redis.increment(RedisKeys.clientTokenRate(Hashing.hashSha256("ck_unknown")), Duration.ofMinutes(1))).thenReturn(1L);

            assertRefused("ck_unknown", SECRET);
            verify(passwordEncoder).matches(SECRET, "dummy-hash");
        }

        @Test
        @DisplayName("an inactive client")
        void inactiveClient() {
            clientIs(client -> client.setStatus(RecordStatus.INACTIVE.name()));

            assertRefused(KEY, SECRET);
        }

        @Test
        @DisplayName("a client whose service account is disabled")
        void disabledUser() {
            clientIs(client -> { });
            when(userAccountService.findById(SERVICE_USER)).thenReturn(Optional.of(account(SERVICE_USER, RecordStatus.INACTIVE.name())));

            assertRefused(KEY, SECRET);
        }
    }

    @Nested
    @DisplayName("rate limit: 10 calls per client key per minute, then 429, with no lockout")
    class RateLimit {

        @Test
        @DisplayName("the 10th call in a minute still signs in")
        void tenthAllowed() {
            clientIs(client -> { });
            when(redis.increment(RATE_KEY, Duration.ofMinutes(1))).thenReturn(10L);

            assertThat(service.signIn(KEY, SECRET)).isEqualTo(PAIR);
        }

        @Test
        @DisplayName("the 11th call is 429 with the seconds left in the window, before the secret is checked")
        void eleventhRefused() {
            when(redis.increment(RATE_KEY, Duration.ofMinutes(1))).thenReturn(11L);
            when(redis.ttl(RATE_KEY)).thenReturn(Duration.ofSeconds(42));

            assertThatThrownBy(() -> service.signIn(KEY, SECRET)).isInstanceOfSatisfying(RateLimitedException.class,
                    e -> assertThat(e.getRetryAfterSeconds()).isEqualTo(42));
            verify(passwordEncoder, never()).matches(anyString(), anyString());
        }
    }
}

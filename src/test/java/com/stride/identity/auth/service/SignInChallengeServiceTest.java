package com.stride.identity.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import com.stride.identity.platform.reference.AccountStatus;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.auth.dto.TokenPairResponse;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.person.Person;
import com.stride.identity.shared.exception.GoneException;
import com.stride.identity.shared.exception.RateLimitedException;
import com.stride.identity.shared.exception.UnauthorizedException;
import com.stride.identity.shared.redis.RedisKeys;
import com.stride.identity.shared.redis.RedisUtil;
import com.stride.identity.shared.util.Sha256Hasher;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@DisplayName("SignInChallengeService: the code step of back-office sign-in")
class SignInChallengeServiceTest {

    private static final String CHALLENGE = "11111111-1111-1111-1111-111111111111";
    private static final String CODE_HASH = Sha256Hasher.hashSha256(CHALLENGE + ":123456");

    @Mock
    private UserAccountRepository users;
    @Mock
    private RedisUtil redis;
    @Mock
    private SignInCodeNotifier notifier;
    @Mock
    private SessionService sessions;

    private final AuthProperties properties = new AuthProperties();
    private SignInChallengeService service;

    @BeforeEach
    void setUp() {
        service = new SignInChallengeService(users, redis, properties, notifier, sessions);
    }

    @Test
    void opensAChallengeSendsTheCodeAndShowsWhereItWentMasked() {
        UserAccount account = account();
        when(notifier.sendCode(eq(account), anyString())).thenReturn(person("254712345678", "amina@stride.example"));

        var result = service.open(account);

        assertThat(result.getMaskedPhone()).isEqualTo("********5678");
        assertThat(result.getMaskedEmail()).isEqualTo("am*****@stride.example");
        String challengeId = result.getChallengeId();
        verify(redis).set(RedisKeys.challenge(challengeId), "7", properties.getChallengeTtl());
        verify(redis).set(RedisKeys.challengeCode(challengeId), Sha256Hasher.hashSha256(challengeId + ":123456"), properties.getChallengeTtl());
    }

    @Test
    void sendsTheStaticCode() {
        UserAccount account = account();
        when(notifier.sendCode(account, "123456")).thenReturn(person(null, "amina@stride.example"));

        service.open(account);

        verify(notifier).sendCode(account, "123456");
    }

    @Test
    void aFailedSendClosesTheChallenge() {
        UserAccount account = account();
        when(notifier.sendCode(eq(account), anyString())).thenThrow(new IllegalStateException("no person"));

        assertThatThrownBy(() -> service.open(account)).isInstanceOf(IllegalStateException.class);
        ArgumentCaptor<String> storedKeys = ArgumentCaptor.forClass(String.class);
        verify(redis, times(2)).set(storedKeys.capture(), anyString(), any());
        String challengeId = storedKeys.getAllValues().getFirst().substring(RedisKeys.challenge("").length());
        verify(redis).delete(RedisKeys.allChallengeKeys(challengeId));
    }

    @Test
    void aWrongCodeCountsDownAndThenClosesTheChallenge() {
        openChallenge(CODE_HASH);
        when(redis.increment(eq(RedisKeys.challengeWrongCount(CHALLENGE)), any())).thenReturn(1L, 5L);

        assertThatThrownBy(() -> service.verify(CHALLENGE, "000000"))
                .isInstanceOf(UnauthorizedException.class).hasMessage("Incorrect code. 4 attempts left.");
        assertThatThrownBy(() -> service.verify(CHALLENGE, "000000")).isInstanceOf(GoneException.class);
        verify(redis).delete(RedisKeys.allChallengeKeys(CHALLENGE));
    }

    @Test
    void theRightCodeOpensTheSessionOnce() {
        UserAccount account = account();
        TokenPairResponse pair = TokenPairResponse.builder().accessToken("a").accessExpireAt(Instant.EPOCH)
                .refreshToken("r").refreshExpireAt(Instant.EPOCH).passwordChangeRequired(true).build();
        openChallenge(CODE_HASH);
        when(redis.getAndDelete(RedisKeys.challenge(CHALLENGE))).thenReturn("7");
        when(users.findById(7L)).thenReturn(Optional.of(account));
        when(sessions.openSession(account)).thenReturn(pair);

        assertThat(service.verify(CHALLENGE, "123456")).isEqualTo(pair);
    }

    @Test
    void aCodeIssuedForAnotherChallengeDoesNotWork() {
        openChallenge(Sha256Hasher.hashSha256("other-challenge:123456"));
        when(redis.increment(eq(RedisKeys.challengeWrongCount(CHALLENGE)), any())).thenReturn(1L);

        assertThatThrownBy(() -> service.verify(CHALLENGE, "123456")).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void aSecondUseOfTheSameChallengeIsGone() {
        openChallenge(CODE_HASH);
        when(redis.getAndDelete(RedisKeys.challenge(CHALLENGE))).thenReturn(null);

        assertThatThrownBy(() -> service.verify(CHALLENGE, "123456")).isInstanceOf(GoneException.class);
        verify(sessions, never()).openSession(any(UserAccount.class));
    }

    @Test
    void anUnknownChallengeIsGone() {
        assertThatThrownBy(() -> service.verify(CHALLENGE, "123456")).isInstanceOf(GoneException.class);
    }

    @Test
    void resendWithinTheCooldownIsRateLimited() {
        when(redis.get(RedisKeys.challenge(CHALLENGE))).thenReturn("7");
        when(redis.setIfAbsent(eq(RedisKeys.challengeResendCooldown(CHALLENGE)), anyString(), any())).thenReturn(false);

        assertThatThrownBy(() -> service.resend(CHALLENGE))
                .isInstanceOfSatisfying(RateLimitedException.class, e -> assertThat(e.getRetryAfter()).contains(Duration.ofSeconds(30)));
        verify(notifier, never()).sendCode(any(), any());
    }

    @Test
    void resendIssuesAFreshCodeAndClearsTheWrongCount() {
        UserAccount account = account();
        when(redis.get(RedisKeys.challenge(CHALLENGE))).thenReturn("7");
        when(redis.setIfAbsent(eq(RedisKeys.challengeResendCooldown(CHALLENGE)), anyString(), any())).thenReturn(true);
        when(redis.increment(eq(RedisKeys.challengeResends(CHALLENGE)), any())).thenReturn(1L);
        when(users.findById(7L)).thenReturn(Optional.of(account));

        service.resend(CHALLENGE);

        verify(redis).delete(RedisKeys.challengeWrongCount(CHALLENGE));
        verify(notifier).sendCode(eq(account), anyString());
    }

    private void openChallenge(String codeHash) {
        when(redis.get(RedisKeys.challenge(CHALLENGE))).thenReturn("7");
        when(redis.get(RedisKeys.challengeCode(CHALLENGE))).thenReturn(codeHash);
    }

    private static UserAccount account() {
        UserAccount account = new UserAccount();
        ReflectionTestUtils.setField(account, "id", 7L);
        ReflectionTestUtils.setField(account, "personId", 3L);
        account.setStatus(AccountStatus.ACTIVE);
        return account;
    }

    private static Person person(String phone, String email) {
        Person person = new Person();
        person.setPhoneNumber(phone);
        person.setEmail(email);
        return person;
    }
}

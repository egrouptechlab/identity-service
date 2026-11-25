package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.auth.dto.LoginChallengeResponseDto;
import com.egroup.creawmerl.platform.auth.dto.TokenPairResponseDto;
import com.egroup.creawmerl.channels.notification.dto.OtpMessage;
import com.egroup.creawmerl.channels.notification.service.NotificationService;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.GoneException;
import com.egroup.creawmerl.shared.exception.LockedException;
import com.egroup.creawmerl.shared.exception.RateLimitedException;
import com.egroup.creawmerl.shared.exception.ServiceUnavailableException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.JsonUtils;
import com.egroup.creawmerl.platform.usermanagement.dto.UserAccount;
import com.egroup.creawmerl.platform.usermanagement.model.UserStatus;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.Optional;

import static com.egroup.creawmerl.platform.auth.service.AuthTestData.CODE;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.CODE_HASH;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.PROPERTIES;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.account;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.activeAccount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SignInService: password, then code (Task 01 §8 items 1–3)")
class SignInServiceTest {

    private static final String CHALLENGE_ID = "c0ffee00-0000-4000-8000-000000000001";

    @Mock
    private UserAccountService userAccountService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RedisUtil redis;
    @Mock
    private OneTimeCodeService oneTimeCodes;
    @Mock
    private NotificationService notification;
    @Mock
    private SessionService sessionService;
    @Mock
    private AuthMetrics metrics;

    private SignInService service;

    @BeforeEach
    void setUp() {
        lenient().when(passwordEncoder.encode(anyString())).thenReturn("dummy-hash");
        lenient().when(oneTimeCodes.generateCode()).thenReturn(CODE);
        lenient().when(oneTimeCodes.encode(CODE)).thenReturn(CODE_HASH);
        lenient().when(oneTimeCodes.matches(anyString(), eq(CODE_HASH))).thenAnswer(call -> CODE.equals(call.getArgument(0)));
        service = new SignInService(userAccountService, passwordEncoder, redis, PROPERTIES, oneTimeCodes, notification, sessionService,
                new SignInLockout(redis, PROPERTIES, metrics), metrics);
    }

    private static String lockoutSubject(final int userId) {
        return SignInLockout.subjectFor(Optional.of(activeAccount(userId)), "ignored");
    }

    @Nested
    @DisplayName("login")
    class Login {

        @Test
        @DisplayName("a valid password opens a challenge, sends the code and returns only the challenge with masked contacts")
        void success() {
            when(userAccountService.findByUsernameOrEmail("user4")).thenReturn(Optional.of(activeAccount(4)));
            when(passwordEncoder.matches("secret", "password-hash")).thenReturn(true);

            LoginChallengeResponseDto challenge = service.login("user4", "secret");

            assertThat(challenge.challengeId()).isNotBlank();
            assertThat(challenge.maskedPhone()).isEqualTo("0711***344");
            assertThat(challenge.maskedEmail()).doesNotContain("user4@");
            ArgumentCaptor<String> stored = ArgumentCaptor.forClass(String.class);
            verify(redis).set(eq(RedisKeys.challenge(challenge.challengeId())), stored.capture(), eq(Duration.ofMinutes(10)));
            assertThat(stored.getValue()).contains(CODE_HASH).doesNotContain(CODE);
            ArgumentCaptor<OtpMessage> sent = ArgumentCaptor.forClass(OtpMessage.class);
            verify(notification).sendOtp(sent.capture());
            assertThat(sent.getValue().code()).isEqualTo(CODE);
            assertThat(sent.getValue().purpose()).isEqualTo(OtpMessage.OtpPurpose.SIGN_IN);
            verify(redis).delete(RedisKeys.signInFailures(lockoutSubject(4)));
            verify(sessionService, never()).openSession(any(Integer.class));
        }

        @Test
        @DisplayName("an unknown username is checked against a dummy hash and gets the same 403 as a wrong password")
        void unknownUser() {
            when(userAccountService.findByUsernameOrEmail("ghost")).thenReturn(Optional.empty());
            when(redis.increment(anyString(), eq(Duration.ofMinutes(15)))).thenReturn(1L);
            String wrongPasswordMessage = SignInLockout.WRONG_CREDENTIALS.formatted(4, "s");

            assertThatThrownBy(() -> service.login("ghost", "secret")).isInstanceOf(ForbiddenException.class).hasMessage(wrongPasswordMessage);
            verify(passwordEncoder).matches("secret", "dummy-hash");
            verify(redis).increment(RedisKeys.signInFailures(Hashing.hashIdentifier("name:ghost")), Duration.ofMinutes(15));
        }

        @ParameterizedTest
        @EnumSource(value = UserStatus.class, names = {"INACTIVE", "INVITED"})
        @DisplayName("inactive and invited users get the same 403 as a wrong password, even with the right one")
        void cannotSignIn(final UserStatus status) {
            when(userAccountService.findByUsernameOrEmail("user4")).thenReturn(Optional.of(account(4, status.name())));
            when(passwordEncoder.matches("secret", "password-hash")).thenReturn(true);
            when(redis.increment(anyString(), any())).thenReturn(1L);

            assertThatThrownBy(() -> service.login("user4", "secret")).isInstanceOf(ForbiddenException.class)
                    .hasMessage(SignInLockout.WRONG_CREDENTIALS.formatted(4, "s"));
            verify(notification, never()).sendOtp(any());
        }

        @Test
        @DisplayName("a deleted user gets the same 403")
        void deleted() {
            UserAccount deleted = new UserAccount(4, "user4", null, null, "password-hash", RecordStatus.ACTIVE.name(), true);
            when(userAccountService.findByUsernameOrEmail("user4")).thenReturn(Optional.of(deleted));
            when(passwordEncoder.matches("secret", "password-hash")).thenReturn(true);
            when(redis.increment(anyString(), any())).thenReturn(1L);

            assertThatThrownBy(() -> service.login("user4", "secret")).isInstanceOf(ForbiddenException.class);
        }

        @Test
        @DisplayName("the fifth failure locks sign-in for 15 minutes (423)")
        void lockout() {
            when(userAccountService.findByUsernameOrEmail("user4")).thenReturn(Optional.of(activeAccount(4)));
            when(redis.increment(RedisKeys.signInFailures(lockoutSubject(4)), Duration.ofMinutes(15))).thenReturn(5L);

            assertThatThrownBy(() -> service.login("user4", "wrong")).isInstanceOf(LockedException.class);
            verify(redis).set(RedisKeys.signInLock(lockoutSubject(4)), RedisUtil.MARKER, Duration.ofMinutes(15));
        }

        @Test
        @DisplayName("while locked, even the right password gets 423 and isn't checked")
        void locked() {
            when(userAccountService.findByUsernameOrEmail("user4")).thenReturn(Optional.of(activeAccount(4)));
            when(redis.get(RedisKeys.signInLock(lockoutSubject(4)))).thenReturn(RedisUtil.MARKER);

            assertThatThrownBy(() -> service.login("user4", "secret")).isInstanceOf(LockedException.class);
            verify(passwordEncoder, never()).matches(anyString(), anyString());
        }

        @Test
        @DisplayName("username and email share one account's lockout; unknown identifiers lock by their own hash")
        void sharedLockout() {
            Optional<UserAccount> known = Optional.of(activeAccount(4));
            assertThat(SignInLockout.subjectFor(known, "user4")).isEqualTo(SignInLockout.subjectFor(known, "user4@creaw.org"));
            assertThat(SignInLockout.subjectFor(Optional.empty(), "Ghost ")).isEqualTo(SignInLockout.subjectFor(Optional.empty(), "ghost"));
        }

        @Test
        @DisplayName("a delivery failure is a 503 and leaves no open challenge")
        void deliveryFailure() {
            when(userAccountService.findByUsernameOrEmail("user4")).thenReturn(Optional.of(activeAccount(4)));
            when(passwordEncoder.matches("secret", "password-hash")).thenReturn(true);
            doThrow(new ServiceUnavailableException("We could not send your code.", null)).when(notification).sendOtp(any());

            assertThatThrownBy(() -> service.login("user4", "secret")).isInstanceOf(ServiceUnavailableException.class);
            ArgumentCaptor<String> challengeId = ArgumentCaptor.forClass(String.class);
            verify(redis).addToSet(eq(RedisKeys.userChallenges(4)), challengeId.capture(), any());
            verify(redis).delete(RedisKeys.allChallengeKeys(challengeId.getValue()));
        }
    }

    @Nested
    @DisplayName("verify and resend")
    class Codes {

        @BeforeEach
        void openChallenge() {
            lenient().when(redis.get(RedisKeys.challenge(CHALLENGE_ID))).thenReturn(JsonUtils.toJson(new SignInService.Challenge(4, CODE_HASH)));
        }

        @Test
        @DisplayName("the right code consumes the challenge and opens a session")
        void rightCode() {
            TokenPairResponseDto pair = new TokenPairResponseDto("access", null, "refresh", null);
            when(redis.getAndDelete(RedisKeys.challenge(CHALLENGE_ID))).thenReturn("{}");
            when(userAccountService.findById(4)).thenReturn(Optional.of(activeAccount(4)));
            when(sessionService.openSession(4)).thenReturn(pair);

            assertThat(service.verifyCode(CHALLENGE_ID, CODE)).isSameAs(pair);
            verify(redis).delete(RedisKeys.allChallengeKeys(CHALLENGE_ID));
        }

        @Test
        @DisplayName("the right code works only once: a second use finds the challenge gone (410)")
        void singleUse() {
            when(redis.getAndDelete(RedisKeys.challenge(CHALLENGE_ID))).thenReturn(null);

            assertThatThrownBy(() -> service.verifyCode(CHALLENGE_ID, CODE)).isInstanceOf(GoneException.class);
            verify(sessionService, never()).openSession(any(Integer.class));
        }

        @Test
        @DisplayName("a wrong code is 403 with the attempts left; the fifth ends the challenge (410)")
        void wrongCodes() {
            when(redis.increment(RedisKeys.challengeWrongCount(CHALLENGE_ID), Duration.ofMinutes(10))).thenReturn(4L, 5L);

            assertThatThrownBy(() -> service.verifyCode(CHALLENGE_ID, "000000")).isInstanceOf(ForbiddenException.class)
                    .hasMessage(SignInService.WRONG_CODE.formatted(1, ""));
            assertThatThrownBy(() -> service.verifyCode(CHALLENGE_ID, "000000")).isInstanceOf(GoneException.class);
            verify(redis).delete(RedisKeys.allChallengeKeys(CHALLENGE_ID));
        }

        @Test
        @DisplayName("an expired or unknown challenge is 410, for verify and resend")
        void expired() {
            assertThatThrownBy(() -> service.verifyCode("unknown", CODE)).isInstanceOf(GoneException.class);
            assertThatThrownBy(() -> service.resendCode("unknown")).isInstanceOf(GoneException.class);
        }

        @Test
        @DisplayName("a user disabled since the password step can't complete sign-in (410)")
        void disabledMeanwhile() {
            when(redis.getAndDelete(RedisKeys.challenge(CHALLENGE_ID))).thenReturn("{}");
            when(userAccountService.findById(4)).thenReturn(Optional.of(account(4, RecordStatus.INACTIVE.name())));

            assertThatThrownBy(() -> service.verifyCode(CHALLENGE_ID, CODE)).isInstanceOf(GoneException.class);
        }

        @Test
        @DisplayName("resend replaces the code, restarts its validity and clears the wrong-code count")
        void resend() {
            when(redis.setIfAbsent(RedisKeys.challengeResendCooldown(CHALLENGE_ID), RedisUtil.MARKER, Duration.ofSeconds(30))).thenReturn(true);
            when(redis.increment(RedisKeys.challengeResends(CHALLENGE_ID), Duration.ofMinutes(10))).thenReturn(1L);
            when(userAccountService.findById(4)).thenReturn(Optional.of(activeAccount(4)));

            service.resendCode(CHALLENGE_ID);

            verify(redis).set(eq(RedisKeys.challenge(CHALLENGE_ID)), anyString(), eq(Duration.ofMinutes(10)));
            verify(redis).delete(RedisKeys.challengeWrongCount(CHALLENGE_ID));
            verify(notification).sendOtp(any());
        }

        @Test
        @DisplayName("resend within the cooldown is 429 with the seconds left as Retry-After")
        void resendCooldown() {
            when(redis.setIfAbsent(RedisKeys.challengeResendCooldown(CHALLENGE_ID), RedisUtil.MARKER, Duration.ofSeconds(30))).thenReturn(false);
            when(redis.ttl(RedisKeys.challengeResendCooldown(CHALLENGE_ID))).thenReturn(Duration.ofSeconds(12));

            assertThatThrownBy(() -> service.resendCode(CHALLENGE_ID))
                    .isInstanceOfSatisfying(RateLimitedException.class, e -> assertThat(e.getRetryAfterSeconds()).isEqualTo(12));
        }

        @Test
        @DisplayName("past five resends is 429")
        void resendLimit() {
            when(redis.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);
            when(redis.increment(RedisKeys.challengeResends(CHALLENGE_ID), Duration.ofMinutes(10))).thenReturn(6L);

            assertThatThrownBy(() -> service.resendCode(CHALLENGE_ID)).isInstanceOf(RateLimitedException.class);
            verify(notification, never()).sendOtp(any());
        }

        @Test
        @DisplayName("a failed resend lifts the cooldown so the user can try again at once")
        void resendFailure() {
            when(redis.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);
            when(redis.increment(RedisKeys.challengeResends(CHALLENGE_ID), Duration.ofMinutes(10))).thenReturn(1L);
            when(userAccountService.findById(4)).thenReturn(Optional.of(activeAccount(4)));
            doThrow(new ServiceUnavailableException("We could not send your code.", null)).when(notification).sendOtp(any());

            assertThatThrownBy(() -> service.resendCode(CHALLENGE_ID)).isInstanceOf(ServiceUnavailableException.class);
            verify(redis).delete(RedisKeys.challengeResendCooldown(CHALLENGE_ID));
        }
    }
}

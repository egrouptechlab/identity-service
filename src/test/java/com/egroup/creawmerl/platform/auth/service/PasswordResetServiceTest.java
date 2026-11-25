package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.auth.dto.PasswordResetResponseDto;
import com.egroup.creawmerl.channels.notification.dto.OtpMessage;
import com.egroup.creawmerl.channels.notification.service.NotificationService;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.RateLimitedException;
import com.egroup.creawmerl.shared.exception.UnauthorizedException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.JsonUtils;
import com.egroup.creawmerl.shared.util.Masking;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static com.egroup.creawmerl.platform.auth.service.AuthTestData.CLOCK;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.CODE;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.CODE_HASH;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.NOW;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.PASSWORD;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.PROPERTIES;
import static com.egroup.creawmerl.platform.auth.service.AuthTestData.activeAccount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PasswordResetService: forgot password and invitations (Task 01 §8 item 4)")
class PasswordResetServiceTest {

    private static final String EMAIL = "user4@creaw.org";
    private static final String EMAIL_HASH = Hashing.hashIdentifier(EMAIL);
    private static final String ENTRY_KEY = RedisKeys.passwordReset(EMAIL_HASH);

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

    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        lenient().when(oneTimeCodes.generateCode()).thenReturn(CODE);
        lenient().when(oneTimeCodes.encode(CODE)).thenReturn(CODE_HASH);
        lenient().when(oneTimeCodes.matches(anyString(), eq(CODE_HASH))).thenAnswer(call -> CODE.equals(call.getArgument(0)));
        service = new PasswordResetService(userAccountService, passwordEncoder, redis, PROPERTIES, oneTimeCodes, notification, sessionService,
                new SignInLockout(redis, PROPERTIES, metrics), new ResetCodeStore(redis, PROPERTIES, oneTimeCodes, CLOCK, metrics), metrics);
    }

    private void storedEntry(final Integer userId, final boolean verified, final Instant expiresAt) {
        when(redis.get(ENTRY_KEY)).thenReturn(JsonUtils.toJson(new ResetCodeStore.ResetEntry(userId, CODE_HASH, verified, expiresAt)));
    }

    @Test
    @DisplayName("registered and unregistered emails get the same response; only a registered one is sent a code, after the commit")
    void requestReset() {
        when(redis.setIfAbsent(any(), any(), any())).thenReturn(true);
        when(userAccountService.findByEmail(EMAIL)).thenReturn(Optional.of(activeAccount(4)));
        when(userAccountService.findByEmail("ghost@creaw.org")).thenReturn(Optional.empty());

        PasswordResetResponseDto known = service.requestReset(EMAIL);
        PasswordResetResponseDto unknown = service.requestReset("ghost@creaw.org");

        assertThat(known).isEqualTo(unknown).isEqualTo(new PasswordResetResponseDto(Masking.GENERIC_PHONE, NOW.plus(Duration.ofMinutes(30))));
        ArgumentCaptor<OtpMessage> sent = ArgumentCaptor.forClass(OtpMessage.class);
        verify(notification).sendOtpAfterCommit(sent.capture());
        assertThat(sent.getValue().purpose()).isEqualTo(OtpMessage.OtpPurpose.PASSWORD_RESET);
        verify(redis).set(eq(ENTRY_KEY), any(), eq(Duration.ofMinutes(30)));
    }

    @Test
    @DisplayName("a second request within the minute → 429, the same for an unregistered email; no code is stored or sent")
    void requestCooldown() {
        when(redis.setIfAbsent(eq(RedisKeys.passwordResetCooldown(EMAIL_HASH)), any(), eq(Duration.ofSeconds(60)))).thenReturn(false);
        when(redis.ttl(RedisKeys.passwordResetCooldown(EMAIL_HASH))).thenReturn(Duration.ofSeconds(42));
        String ghostHash = Hashing.hashIdentifier("ghost@creaw.org");
        when(redis.setIfAbsent(eq(RedisKeys.passwordResetCooldown(ghostHash)), any(), eq(Duration.ofSeconds(60)))).thenReturn(false);

        assertThatThrownBy(() -> service.requestReset(EMAIL))
                .isInstanceOfSatisfying(RateLimitedException.class, e -> assertThat(e.getRetryAfterSeconds()).isEqualTo(42));
        assertThatThrownBy(() -> service.requestReset("ghost@creaw.org")).isInstanceOf(RateLimitedException.class);
        verify(redis, never()).set(eq(ENTRY_KEY), any(), any());
        verifyNoInteractions(userAccountService, notification);
    }

    @Test
    @DisplayName("more than five requests in an hour → 429, so codes can't be guessed five at a time without end")
    void requestHourlyLimit() {
        when(redis.setIfAbsent(eq(RedisKeys.passwordResetCooldown(EMAIL_HASH)), any(), eq(Duration.ofSeconds(60)))).thenReturn(true);
        when(redis.increment(RedisKeys.passwordResetRequests(EMAIL_HASH), Duration.ofHours(1))).thenReturn(6L);
        when(redis.ttl(RedisKeys.passwordResetRequests(EMAIL_HASH))).thenReturn(Duration.ofMinutes(20));

        assertThatThrownBy(() -> service.requestReset(EMAIL))
                .isInstanceOfSatisfying(RateLimitedException.class, e -> assertThat(e.getRetryAfterSeconds()).isEqualTo(1200));
        verify(redis, never()).set(eq(ENTRY_KEY), any(), any());
        verifyNoInteractions(notification);
    }

    @Test
    @DisplayName("cancelling removes the pending code and its attempt count")
    void cancel() {
        service.cancelReset(EMAIL);

        verify(redis).delete(ENTRY_KEY, RedisKeys.passwordResetAttempts(EMAIL_HASH));
    }

    @Test
    @DisplayName("an unregistered email's entry has no user, so no code can ever verify it")
    void unregisteredNeverVerifies() {
        storedEntry(null, false, NOW.plus(Duration.ofMinutes(30)));
        when(redis.increment(RedisKeys.passwordResetAttempts(EMAIL_HASH), Duration.ofMinutes(30))).thenReturn(1L);

        assertThatThrownBy(() -> service.verifyCode(EMAIL, CODE)).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("five incorrect codes invalidate the code")
    void attempts() {
        storedEntry(4, false, NOW.plus(Duration.ofMinutes(30)));
        when(redis.increment(RedisKeys.passwordResetAttempts(EMAIL_HASH), Duration.ofMinutes(30))).thenReturn(4L, 5L);

        assertThatThrownBy(() -> service.verifyCode(EMAIL, "000000")).isInstanceOf(UnauthorizedException.class);
        verify(redis, never()).delete(ENTRY_KEY, RedisKeys.passwordResetAttempts(EMAIL_HASH));
        assertThatThrownBy(() -> service.verifyCode(EMAIL, "000000")).isInstanceOf(UnauthorizedException.class);
        verify(redis).delete(ENTRY_KEY, RedisKeys.passwordResetAttempts(EMAIL_HASH));
    }

    @Test
    @DisplayName("the right code marks the entry verified for the rest of its life")
    void rightCodeMarksVerified() {
        storedEntry(4, false, NOW.plus(Duration.ofMinutes(20)));
        when(redis.setIfPresent(eq(ENTRY_KEY), anyString(), eq(Duration.ofMinutes(20)))).thenReturn(true);

        service.verifyCode(EMAIL, CODE);

        ArgumentCaptor<String> entry = ArgumentCaptor.forClass(String.class);
        verify(redis).setIfPresent(eq(ENTRY_KEY), entry.capture(), any());
        assertThat(JsonUtils.fromJson(entry.getValue(), ResetCodeStore.ResetEntry.class).orElseThrow().verified()).isTrue();
    }

    @Test
    @DisplayName("an expired code and an unknown entry are 401")
    void expired() {
        storedEntry(4, false, NOW);
        assertThatThrownBy(() -> service.verifyCode(EMAIL, CODE)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.verifyCode("ghost@creaw.org", CODE)).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("an unverified code can't change the password")
    void unverified() {
        storedEntry(4, false, NOW.plus(Duration.ofMinutes(20)));

        assertThatThrownBy(() -> service.confirmReset(EMAIL, CODE, PASSWORD)).isInstanceOf(UnauthorizedException.class);
        verify(userAccountService, never()).changePassword(anyInt(), anyString());
    }

    @Test
    @DisplayName("a verified code changes the password once, revokes every session and clears the lockout")
    void confirm() {
        storedEntry(4, true, NOW.plus(Duration.ofMinutes(20)));
        when(userAccountService.findById(4)).thenReturn(Optional.of(activeAccount(4)));
        when(passwordEncoder.matches(PASSWORD, "password-hash")).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn("new-hash");
        when(redis.getAndDelete(ENTRY_KEY)).thenReturn("{}");

        service.confirmReset(EMAIL, CODE, PASSWORD);

        verify(userAccountService).changePassword(4, "new-hash");
        verify(sessionService).revokeAllSessions(4);
        String lockoutSubject = SignInLockout.subjectFor(Optional.of(activeAccount(4)), "user4");
        verify(redis).delete(RedisKeys.signInLock(lockoutSubject), RedisKeys.signInFailures(lockoutSubject));
    }

    @Test
    @DisplayName("a code already consumed by another confirmation is 401")
    void alreadyUsed() {
        storedEntry(4, true, NOW.plus(Duration.ofMinutes(20)));
        when(userAccountService.findById(4)).thenReturn(Optional.of(activeAccount(4)));
        when(redis.getAndDelete(ENTRY_KEY)).thenReturn(null);

        assertThatThrownBy(() -> service.confirmReset(EMAIL, CODE, PASSWORD)).isInstanceOf(UnauthorizedException.class);
        verify(userAccountService, never()).changePassword(anyInt(), anyString());
    }

    @Test
    @DisplayName("a weak password is 422 PASSWORD_TOO_WEAK before the code is even read, so it stays usable")
    void weakPassword() {
        assertThatThrownBy(() -> service.confirmReset(EMAIL, CODE, "short"))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PASSWORD_TOO_WEAK));
        verifyNoInteractions(redis);
    }

    @Test
    @DisplayName("the current password is 422 PASSWORD_REUSED and leaves the code usable")
    void reusedPassword() {
        storedEntry(4, true, NOW.plus(Duration.ofMinutes(20)));
        when(userAccountService.findById(4)).thenReturn(Optional.of(activeAccount(4)));
        when(passwordEncoder.matches(PASSWORD, "password-hash")).thenReturn(true);

        assertThatThrownBy(() -> service.confirmReset(EMAIL, CODE, PASSWORD))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PASSWORD_REUSED));
        verify(redis, never()).getAndDelete(anyString());
    }

    @Test
    @DisplayName("an invitation stores a 30-minute code for the user and sends it after the commit; without an email nothing is sent")
    void invitation() {
        service.sendInvitation(4, EMAIL, "0711203344");

        verify(redis).set(eq(ENTRY_KEY), anyString(), eq(Duration.ofMinutes(30)));
        ArgumentCaptor<OtpMessage> sent = ArgumentCaptor.forClass(OtpMessage.class);
        verify(notification).sendOtpAfterCommit(sent.capture());
        assertThat(sent.getValue().purpose()).isEqualTo(OtpMessage.OtpPurpose.INVITATION);

        service.sendInvitation(5, null, "0711203344");
        verify(metrics).count(AuthMetrics.AuthEvent.INVITATION_SKIPPED);
    }
}

package com.stride.identity.auth.service;

import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.shared.exception.LockedException;
import com.stride.identity.shared.exception.UnauthorizedException;
import com.stride.identity.shared.redis.RedisKeys;
import com.stride.identity.shared.redis.RedisUtil;
import com.stride.identity.shared.util.Hashing;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SignInLockout: counts failed sign-ins per subject and locks at the threshold")
class SignInLockoutTest {

    @Mock
    private RedisUtil redis;

    private AuthProperties properties;
    private SignInLockout lockout;

    @BeforeEach
    void setUp() {
        properties = new AuthProperties();
        lockout = new SignInLockout(redis, properties);
    }

    @Test
    void doesNothingBeforeTheThreshold() {
        when(redis.increment(any(), any())).thenReturn(1L);
        RuntimeException thrown = lockout.recordFailure("subject");
        assertThat(thrown).isInstanceOf(UnauthorizedException.class);
        verify(redis, never()).set(eq(RedisKeys.signInLock("subject")), any(), any());
    }

    @Test
    void locksOnceTheThresholdIsReached() {
        when(redis.increment(any(), any())).thenReturn(5L); // properties.getLockoutThreshold() == 5
        RuntimeException thrown = lockout.recordFailure("subject");
        assertThat(thrown).isInstanceOf(LockedException.class);
        verify(redis).set(eq(RedisKeys.signInLock("subject")), eq(RedisUtil.MARKER), eq(properties.getLockoutDuration()));
    }

    @Test
    void requireNotLockedThrowsWhileTheLockKeyExists() {
        when(redis.get(RedisKeys.signInLock("subject"))).thenReturn(RedisUtil.MARKER);
        assertThatThrownBy(() -> lockout.requireNotLocked("subject")).isInstanceOf(LockedException.class);
    }

    @Test
    void requireNotLockedPassesOnceTheRightPasswordClearedFailures() {
        when(redis.get(RedisKeys.signInLock("subject"))).thenReturn(null);
        assertThatCode(() -> lockout.requireNotLocked("subject")).doesNotThrowAnyException();
    }

    @Test
    void subjectForTwoCaseVariantsOfAnUnknownUsernameShareOneCounter() {
        assertThat(lockout.subjectForIdentifier(" Admin ")).isEqualTo(lockout.subjectForIdentifier("ADMIN"));
    }

    @Test
    void subjectForAKnownAccountKeysOnTheAccountIdNeverOnAUsername() {
        assertThat(lockout.subjectForAccount(42L)).isEqualTo(Hashing.hashSha256("user:42"));
        assertThat(lockout.subjectForAccount(42L)).isNotEqualTo(lockout.subjectForIdentifier("42"));
    }
}

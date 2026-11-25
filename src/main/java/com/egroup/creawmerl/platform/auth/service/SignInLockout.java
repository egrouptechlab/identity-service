package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.auth.config.AuthProperties;
import com.egroup.creawmerl.platform.auth.service.AuthMetrics.AuthEvent;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.LockedException;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.platform.usermanagement.dto.UserAccount;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * The sign-in lockout (Task 01 §4.1): after {@code lockoutThreshold} wrong passwords in a row,
 * sign-in is locked for {@code lockoutDuration}. For a known account the lockout is per account,
 * whether the username or the email was typed; for an unknown identifier it is per hash of the
 * identifier, so both behave the same and no account is revealed.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SignInLockout {

    static final String WRONG_CREDENTIALS = "Incorrect username or password. %d attempt%s left.";
    static final String LOCKED = "Account locked. Try again in 15 minutes or reset your password.";

    private final RedisUtil redis;
    private final AuthProperties properties;
    private final AuthMetrics metrics;

    /** The lockout subject: the account when the identifier names one, otherwise the identifier itself. */
    public static String subjectFor(final Optional<UserAccount> account, final String identifier) {
        return account.map(SignInLockout::subjectFor)
                .orElseGet(() -> Hashing.hashIdentifier("name:" + identifier.trim()));
    }

    /** The lockout subject of a known account. */
    public static String subjectFor(final UserAccount account) {
        return Hashing.hashSha256("user:" + account.id());
    }

    /** @throws LockedException 423 while sign-in is locked for {@code subject} */
    public void requireNotLocked(final String subject) {
        if (redis.get(RedisKeys.signInLock(subject)) != null) {
            metrics.count(AuthEvent.LOGIN_LOCKED);
            throw new LockedException(LOCKED);
        }
    }

    /**
     * Counts a wrong credential and returns what to throw: a 423 when this failure locks sign-in,
     * otherwise a 403 saying how many attempts are left.
     */
    public RuntimeException recordFailure(final String subject) {
        long failures = redis.increment(RedisKeys.signInFailures(subject), properties.lockoutDuration());
        if (failures >= properties.lockoutThreshold()) {
            redis.set(RedisKeys.signInLock(subject), RedisUtil.MARKER, properties.lockoutDuration());
            redis.delete(RedisKeys.signInFailures(subject));
            metrics.count(AuthEvent.LOGIN_LOCKOUT);
            log.warn("[AUTH][Login] sign-in locked after repeated failures");
            return new LockedException(LOCKED);
        }
        metrics.count(AuthEvent.LOGIN_FAILED);
        return new ForbiddenException(SignInService.attemptsLeftMessage(WRONG_CREDENTIALS, properties.lockoutThreshold() - failures));
    }

    /** Forgets the failures counted so far, after a right password. */
    public void clearFailures(final String subject) {
        redis.delete(RedisKeys.signInFailures(subject));
    }

    /** Lifts the lock and forgets the failures, after a password reset. */
    public void unlock(final UserAccount account) {
        String subject = subjectFor(account);
        redis.delete(RedisKeys.signInLock(subject), RedisKeys.signInFailures(subject));
    }
}

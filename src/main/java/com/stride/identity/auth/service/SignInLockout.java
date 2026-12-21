package com.stride.identity.auth.service;

import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.platform.account.AccountLockoutReader;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.LockedException;
import com.stride.identity.shared.redis.RedisKeys;
import com.stride.identity.shared.redis.RedisUtil;
import com.stride.identity.shared.util.Hashing;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Counts failed sign-in passwords per subject and locks sign-in once the threshold is reached.
 * Redis-only: the failure counter and the lock both expire on their own.
 *
 * <p>The subject is a hash of the account id when the account is known, so every letter-case
 * spelling of the same username shares one counter (the backing collation is case-insensitive);
 * only an unknown username falls back to a hash of the normalized identifier.</p>
 */
@Service
@RequiredArgsConstructor
public class SignInLockout implements AccountLockoutReader {

    private final RedisUtil redisUtil;
    private final AuthProperties properties;

    /**
     * The lock/failure subject for a sign-in attempt: keyed on the account id when the account is
     * known, so {@code Admin}/{@code ADMIN}/{@code aDmIn} share one counter instead of each getting
     * their own threshold; falls back to the normalized identifier only when the account is unknown.
     */
    public String subjectFor(final Long accountId, final String identifier) {
        return accountId != null
                ? Hashing.hashSha256("user:" + accountId)
                : Hashing.hashSha256("name:" + identifier.trim().toLowerCase(Locale.ROOT));
    }

    /** Throws {@link LockedException} while the subject's lock key exists. */
    public void requireNotLocked(final String subject) {
        if (redisUtil.get(RedisKeys.signInLock(subject)) != null) {
            throw new LockedException("Sign-in is temporarily locked. Try again later.");
        }
    }

    /** Whether the account currently has a sign-in lockout, for management screens. */
    @Override
    public boolean isLocked(final long userAccountId, final String username) {
        return redisUtil.get(RedisKeys.signInLock(subjectFor(userAccountId, username))) != null;
    }

    /**
     * Records one failed password for {@code subject}. Once the count reaches the threshold the lock
     * is set and a {@link LockedException} is returned; before that a {@link ForbiddenException} is
     * returned. The caller throws the result.
     */
    public RuntimeException recordFailure(final String subject) {
        // The counter's own TTL is the lockout duration, so a failure streak that goes cold resets.
        long failures = redisUtil.increment(RedisKeys.signInFailures(subject), properties.getLockoutDuration());
        if (failures >= properties.getLockoutThreshold()) {
            redisUtil.set(RedisKeys.signInLock(subject), RedisUtil.MARKER, properties.getLockoutDuration());
            return new LockedException("Too many failed sign-in attempts. Sign-in is locked for a while.");
        }
        return new ForbiddenException("Invalid credentials.");
    }

    /** Clears the failure counter after a successful sign-in. */
    public void clearFailures(final String subject) {
        redisUtil.delete(RedisKeys.signInFailures(subject));
    }

    public void unlock(final String subject) {
        redisUtil.delete(RedisKeys.signInLock(subject));
        clearFailures(subject);
    }
}

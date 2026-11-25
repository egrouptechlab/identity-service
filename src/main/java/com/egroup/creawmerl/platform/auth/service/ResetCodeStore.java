package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.auth.config.AuthProperties;
import com.egroup.creawmerl.platform.auth.service.AuthMetrics.AuthEvent;
import com.egroup.creawmerl.shared.exception.UnauthorizedException;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.JsonUtils;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * The pending password-reset or invitation code for an email, in Redis under the email's hash: one
 * entry at a time, a BCrypt hash of the code, a wrong-attempt counter, and a 30-minute life. Every
 * failure is the same 401, so a caller can't tell an unknown email from a wrong code.
 */
@Component
@RequiredArgsConstructor
public class ResetCodeStore {

    private final RedisUtil redis;
    private final AuthProperties properties;
    private final OneTimeCodeService oneTimeCodes;
    private final Clock clock;
    private final AuthMetrics metrics;

    /**
     * The stored value. {@code userId} is {@code null} for an unknown email, so no code can ever confirm
     * that entry; {@code verified} is set by the verify step and required by confirm.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record ResetEntry(Integer userId, String codeHash, boolean verified, Instant expiresAt) {
    }

    /** Stores a fresh entry (replacing any earlier one), resets the attempt counter, and returns when it expires. */
    public Instant store(final String email, final Integer userId, final String code) {
        String emailHash = Hashing.hashIdentifier(email);
        Instant expiresAt = clock.instant().plus(properties.resetCodeTtl());
        ResetEntry entry = new ResetEntry(userId, oneTimeCodes.encode(code), false, expiresAt);
        redis.set(RedisKeys.passwordReset(emailHash), JsonUtils.toJson(entry), properties.resetCodeTtl());
        redis.delete(RedisKeys.passwordResetAttempts(emailHash));
        return expiresAt;
    }

    /**
     * The entry when {@code code} is right for it. A wrong code counts an attempt, and the last
     * allowed attempt removes the entry.
     *
     * @throws UnauthorizedException 401 for a missing entry or a wrong code
     */
    public ResetEntry findMatching(final String email, final String code) {
        String emailHash = Hashing.hashIdentifier(email);
        String key = RedisKeys.passwordReset(emailHash);
        ResetEntry entry = Optional.ofNullable(redis.get(key))
                .flatMap(json -> JsonUtils.fromJson(json, ResetEntry.class))
                .orElseThrow(ResetCodeStore::invalidCode);

        if (entry.userId() == null || !oneTimeCodes.matches(code, entry.codeHash())) {
            long wrongAttempts = redis.increment(RedisKeys.passwordResetAttempts(emailHash), properties.resetCodeTtl());
            if (wrongAttempts >= properties.resetMaxAttempts()) {
                redis.delete(key, RedisKeys.passwordResetAttempts(emailHash));
                metrics.count(AuthEvent.RESET_EXHAUSTED);
            }
            throw invalidCode();
        }
        return entry;
    }

    /** @throws UnauthorizedException 401 when the entry expired or was consumed in the meantime */
    public void markVerified(final String email, final ResetEntry entry) {
        Duration remaining = Duration.between(clock.instant(), entry.expiresAt());
        if (remaining.isNegative() || remaining.isZero()) {
            // Expired a moment ago; a non-positive TTL would make Redis reject the write (500).
            throw invalidCode();
        }
        // Only if the entry still exists: a confirmation that consumed it in the meantime must stay final.
        ResetEntry verified = new ResetEntry(entry.userId(), entry.codeHash(), true, entry.expiresAt());
        if (!redis.setIfPresent(RedisKeys.passwordReset(Hashing.hashIdentifier(email)), JsonUtils.toJson(verified), remaining)) {
            throw invalidCode();
        }
    }

    /**
     * Removes the entry in one atomic step: of two confirms with the same code, only one succeeds.
     *
     * @throws UnauthorizedException 401 when it was already consumed
     */
    public void consume(final String email) {
        String emailHash = Hashing.hashIdentifier(email);
        if (redis.getAndDelete(RedisKeys.passwordReset(emailHash)) == null) {
            throw invalidCode();
        }
        redis.delete(RedisKeys.passwordResetAttempts(emailHash));
    }

    /** Removes the pending entry, if any. */
    public void cancel(final String email) {
        String emailHash = Hashing.hashIdentifier(email);
        redis.delete(RedisKeys.passwordReset(emailHash), RedisKeys.passwordResetAttempts(emailHash));
    }

    private static UnauthorizedException invalidCode() {
        return new UnauthorizedException(UserMessages.INVALID_CODE);
    }
}

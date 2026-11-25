package com.egroup.creawmerl.shared.redis;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * The only class that talks to Redis. Every value is a string (JSON for structured entries) or an
 * integer counter, and every key is built by {@link RedisKeys}. Kept small so tests can swap in an
 * in-memory fake with the same behaviour.
 */
@Component
@RequiredArgsConstructor
public class RedisUtil {

    /** The value of a key whose presence is all that matters: a lock, a cooldown. */
    public static final String MARKER = "1";

    private static final RedisScript<Long> INCREMENT_WITH_TTL = RedisScript.of(
            "local count = redis.call('INCR', KEYS[1]) if count == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end return count",
            Long.class);

    private static final RedisScript<Long> DELETE_IF_EQUALS = RedisScript.of(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) end return 0",
            Long.class);

    private final StringRedisTemplate redisTemplate;

    /** Returns the value at {@code key}, or {@code null} when the key is missing or expired. */
    public String get(final String key) {
        return redisTemplate.opsForValue().get(key);
    }

    /** Stores {@code value} at {@code key}, replacing any previous value, with the given time to live. */
    public void set(final String key, final String value, final Duration ttl) {
        redisTemplate.opsForValue().set(key, value, ttl);
    }

    /**
     * Stores {@code value} only if {@code key} does not exist yet.
     *
     * @return {@code true} if the value was stored
     */
    public boolean setIfAbsent(final String key, final String value, final Duration ttl) {
        return Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(key, value, ttl));
    }

    /**
     * Replaces the value only if {@code key} still exists, so a write can't bring back a value that
     * another request has just consumed.
     *
     * @return {@code true} if the value was replaced
     */
    public boolean setIfPresent(final String key, final String value, final Duration ttl) {
        return Boolean.TRUE.equals(redisTemplate.opsForValue().setIfPresent(key, value, ttl));
    }

    /**
     * Atomically reads and deletes {@code key}, so exactly one caller can consume a single-use
     * value (a challenge, a reset code, a refresh token).
     *
     * @return the value, or {@code null} if the key was missing or already consumed
     */
    public String getAndDelete(final String key) {
        return redisTemplate.opsForValue().getAndDelete(key);
    }

    /** Deletes the given keys; missing keys are ignored. */
    public void delete(final Collection<String> keys) {
        if (!keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    /**
     * Deletes {@code key} only while it still holds {@code value}, in one step: releasing a lock
     * this way can't remove a lock another request took after this one's expired.
     */
    public void deleteIfEquals(final String key, final String value) {
        redisTemplate.execute(DELETE_IF_EQUALS, List.of(key), value);
    }

    /** Deletes the given keys; missing keys are ignored. */
    public void delete(final String... keys) {
        delete(List.of(keys));
    }

    /**
     * Atomically increments the counter at {@code key} and returns the new value. The time to live
     * is applied only when this increment creates the key, so a fixed window is not pushed back by
     * later increments.
     */
    public long increment(final String key, final Duration ttl) {
        // One script, so a counter can never be left without a TTL (INCR then a failed EXPIRE
        // would lock an account or rate-limit a subject forever).
        Long value = redisTemplate.execute(INCREMENT_WITH_TTL, List.of(key), String.valueOf(ttl.toMillis()));
        return value == null ? 0L : value;
    }

    /** Atomically increments the counter at {@code key}, which never expires, and returns the new value. */
    public long increment(final String key) {
        Long value = redisTemplate.opsForValue().increment(key);
        return value == null ? 0L : value;
    }

    /** Remaining time to live of {@code key}, or {@link Duration#ZERO} when it is missing or has none. */
    public Duration ttl(final String key) {
        Long seconds = redisTemplate.getExpire(key, TimeUnit.SECONDS);
        return seconds == null || seconds < 0 ? Duration.ZERO : Duration.ofSeconds(seconds);
    }

    /** Adds {@code member} to the set at {@code key} and sets the set's time to live to {@code ttl}. */
    public void addToSet(final String key, final String member, final Duration ttl) {
        redisTemplate.opsForSet().add(key, member);
        redisTemplate.expire(key, ttl);
    }

    /** All members of the set at {@code key}; empty when it is missing. */
    public Set<String> members(final String key) {
        Set<String> members = redisTemplate.opsForSet().members(key);
        return members == null ? Set.of() : members;
    }

    /** Removes {@code member} from the set at {@code key}. */
    public void removeFromSet(final String key, final String member) {
        redisTemplate.opsForSet().remove(key, member);
    }
}

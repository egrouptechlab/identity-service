package com.stride.onboarding.shared.redis;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Set;

/**
 * The onboarding backend's own point of contact with Redis (never reuse the MERL app's
 * {@code RedisUtil}, which is removed along with it). Kept small so tests can mock it instead of
 * Redis's own fluent API.
 *
 * <p>Named explicitly: {@code com.egroup.creawmerl}'s own {@code RedisUtil} is scanned into the
 * same application context until foundation part 8 removes it, and bean ids collide on the
 * unqualified class name otherwise.</p>
 */
@Component("onboardingRedisUtil")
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
     * Atomically increments the counter at {@code key} and returns the new value. The time to live
     * is applied only when this increment creates the key, so a fixed window is not pushed back by
     * later increments.
     */
    public long increment(final String key, final Duration ttl) {
        // One script, so a counter can never be left without a TTL (INCR then a failed EXPIRE
        // would lock an account forever).
        Long value = redisTemplate.execute(INCREMENT_WITH_TTL, List.of(key), String.valueOf(ttl.toMillis()));
        return value == null ? 0L : value;
    }

    /** Deletes the given keys; missing keys are ignored. */
    public void delete(final String... keys) {
        if (keys.length > 0) {
            redisTemplate.delete(List.of(keys));
        }
    }

    /**
     * Atomically reads and deletes {@code key}, so exactly one caller can consume a single-use
     * value (a refresh token).
     *
     * @return the value, or {@code null} if the key was missing or already consumed
     */
    public String getAndDelete(final String key) {
        return redisTemplate.opsForValue().getAndDelete(key);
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
     * Deletes {@code key} only while it still holds {@code expectedValue}, in one atomic step: a
     * get-then-delete could remove a lock another request took after this one's expired.
     */
    public void deleteIfEquals(final String key, final String expectedValue) {
        redisTemplate.execute(DELETE_IF_EQUALS, List.of(key), expectedValue);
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
}

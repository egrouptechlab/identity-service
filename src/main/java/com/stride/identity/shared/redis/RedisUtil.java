package com.stride.identity.shared.redis;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Set;

/**
 * The service's single point of contact with Redis. Kept small so tests can mock it instead of
 * Redis's own fluent API.
 */
@Component
@RequiredArgsConstructor
public class RedisUtil {

    /** The value of a key whose presence is all that matters: a lock, a cooldown. */
    public static final String MARKER = "1";

    private final StringRedisTemplate redisTemplate;

    /** Returns the value at {@code key}, or {@code null} when the key is missing or expired. */
    public String get(String key) {
        return redisTemplate.opsForValue().get(key);
    }

    /** Stores {@code value} at {@code key}, replacing any previous value, with the given time to live. */
    public void set(String key, String value, Duration ttl) {
        redisTemplate.opsForValue().set(key, value, ttl);
    }

    /**
     * Increments the counter at {@code key} and returns the new value. The time to live is applied
     * only when this increment creates the counter, so a fixed window is not pushed back by later
     * increments.
     */
    public long increment(String key, Duration ttl) {
        // Create the counter with its TTL first: INCR keeps it, so a failure in between cannot leave
        // a counter that never expires (which would lock an account forever).
        redisTemplate.opsForValue().setIfAbsent(key, "0", ttl);
        Long value = redisTemplate.opsForValue().increment(key);
        if (value == null) {
            return 0L;
        }
        if (value == 1L) {
            // The old counter may have expired between the two calls, and INCR then made one without a TTL.
            redisTemplate.expire(key, ttl);
        }
        return value;
    }

    /** Deletes the given keys; missing keys are ignored. */
    public void delete(String... keys) {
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
    public String getAndDelete(String key) {
        return redisTemplate.opsForValue().getAndDelete(key);
    }

    /**
     * Stores {@code value} only if {@code key} does not exist yet.
     *
     * @return {@code true} if the value was stored
     */
    public boolean setIfAbsent(String key, String value, Duration ttl) {
        return Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(key, value, ttl));
    }

    /**
     * Deletes {@code key} only while it still holds {@code expectedValue}, so a request whose lock
     * expired does not release the one another request took after it. Not atomic: use it only where
     * the lock is not the sole protection.
     */
    public void deleteIfEquals(String key, String expectedValue) {
        if (expectedValue.equals(get(key))) {
            redisTemplate.delete(key);
        }
    }

    /** Adds {@code member} to the set at {@code key} and sets the set's time to live to {@code ttl}. */
    public void addToSet(String key, String member, Duration ttl) {
        redisTemplate.opsForSet().add(key, member);
        redisTemplate.expire(key, ttl);
    }

    /** All members of the set at {@code key}; empty when it is missing. */
    public Set<String> members(String key) {
        Set<String> members = redisTemplate.opsForSet().members(key);
        return members == null ? Set.of() : members;
    }
}

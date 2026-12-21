package com.stride.identity.shared.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
@DisplayName("Redis counters and lock release")
class RedisUtilTest {

    private static final Duration TTL = Duration.ofMinutes(15);

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> values;
    @InjectMocks
    private RedisUtil redisUtil;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(values);
    }

    @Test
    void newCounterGetsItsTtlBeforeItIsIncremented() {
        when(values.increment("counter")).thenReturn(1L);

        assertThat(redisUtil.increment("counter", TTL)).isEqualTo(1L);

        InOrder order = inOrder(values, redisTemplate);
        order.verify(values).setIfAbsent("counter", "0", TTL);
        order.verify(values).increment("counter");
        order.verify(redisTemplate).expire("counter", TTL);
    }

    @Test
    void laterIncrementsDoNotExtendTheWindow() {
        when(values.increment("counter")).thenReturn(2L);

        assertThat(redisUtil.increment("counter", TTL)).isEqualTo(2L);

        verify(redisTemplate, never()).expire(anyString(), any(Duration.class));
    }

    @Test
    void releasesALockItStillOwns() {
        when(values.get("lock")).thenReturn("mine");

        redisUtil.deleteIfEquals("lock", "mine");

        verify(redisTemplate).delete("lock");
    }

    @Test
    void leavesALockAnotherRequestTook() {
        when(values.get("lock")).thenReturn("theirs");

        redisUtil.deleteIfEquals("lock", "mine");

        verify(redisTemplate, never()).delete(anyString());
    }
}

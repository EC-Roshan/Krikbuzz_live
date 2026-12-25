package com.krikbuzz.live.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.krikbuzz.live.config.ChatProperties;
import com.krikbuzz.live.exception.RateLimitExceededException;
import com.krikbuzz.live.exception.ServiceUnavailableException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

class RedisChatRateLimiterUnitTest {

    @Test
    @SuppressWarnings("unchecked")
    void allowsWithinWindowThrows429WhenExceededAnd503WhenRedisDown() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ChatProperties props = new ChatProperties(5, 10, "redis");
        Clock clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);
        RedisChatRateLimiter limiter = new RedisChatRateLimiter(redisTemplate, props, clock);

        UUID userId = UUID.randomUUID();
        when(redisTemplate.execute(any(RedisScript.class), eq(List.of("krikbuzz:ratelimit:chat:demo:" + userId)),
                any(), any(), any(), any()))
                .thenReturn(List.of(1L, 0L))
                .thenReturn(List.of(0L, 4200L))
                .thenThrow(new RedisConnectionFailureException("Redis down"));

        // 1. Allowed
        limiter.checkAndConsume("demo", userId);

        // 2. Rate limited -> 429 with Retry-After >= 5s
        assertThatThrownBy(() -> limiter.checkAndConsume("demo", userId))
                .isInstanceOf(RateLimitExceededException.class)
                .satisfies(ex -> assertThat(((RateLimitExceededException) ex).getRetryAfterSeconds()).isEqualTo(5L));

        // 3. Redis unavailable -> fail closed 503
        assertThatThrownBy(() -> limiter.checkAndConsume("demo", userId))
                .isInstanceOf(ServiceUnavailableException.class);
    }
}

package com.krikbuzz.live.chat;

import com.krikbuzz.live.config.ChatProperties;
import com.krikbuzz.live.exception.RateLimitExceededException;
import com.krikbuzz.live.exception.ServiceUnavailableException;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
public class RedisChatRateLimiter implements ChatRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RedisChatRateLimiter.class);

    private static final String SLIDING_WINDOW_LUA = """
            local key = KEYS[1]
            local nowMs = tonumber(ARGV[1])
            local windowMs = tonumber(ARGV[2])
            local maxAttempts = tonumber(ARGV[3])
            local member = ARGV[4]

            redis.call('ZREMRANGEBYSCORE', key, '-inf', nowMs - windowMs)
            local count = redis.call('ZCARD', key)
            if count >= maxAttempts then
                local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
                local retryMs = windowMs
                if oldest[2] then
                    retryMs = math.max(1000, (tonumber(oldest[2]) + windowMs) - nowMs)
                end
                return {0, retryMs}
            end
            redis.call('ZADD', key, nowMs, member)
            redis.call('PEXPIRE', key, windowMs + 1000)
            return {1, 0}
            """;

    private final StringRedisTemplate redisTemplate;
    private final ChatProperties properties;
    private final Clock clock;
    private final DefaultRedisScript<List> script;

    public RedisChatRateLimiter(
            StringRedisTemplate redisTemplate,
            ChatProperties properties,
            Clock clock
    ) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.clock = clock;
        this.script = new DefaultRedisScript<>(SLIDING_WINDOW_LUA, List.class);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void checkAndConsume(String matchId, UUID userId) {
        String key = "krikbuzz:ratelimit:chat:" + matchId + ":" + userId;
        long nowMs = clock.instant().toEpochMilli();
        long windowMs = Math.max(1, properties.windowSeconds()) * 1000L;
        int maxAttempts = Math.max(1, properties.maxAttemptsPerWindow());
        String member = nowMs + ":" + UUID.randomUUID();

        List<Object> result;
        try {
            result = redisTemplate.execute(
                    script,
                    List.of(key),
                    String.valueOf(nowMs),
                    String.valueOf(windowMs),
                    String.valueOf(maxAttempts),
                    member
            );
        } catch (DataAccessException ex) {
            log.error("Redis rate limiter unavailable; failing closed", ex);
            throw new ServiceUnavailableException("RATE_LIMITER_UNAVAILABLE", "Chat rate limiter is temporarily unavailable");
        }

        if (result == null || result.size() < 2) {
            throw new ServiceUnavailableException("RATE_LIMITER_UNAVAILABLE", "Chat rate limiter returned invalid response");
        }

        long allowed = ((Number) result.get(0)).longValue();
        if (allowed == 0L) {
            long retryMs = ((Number) result.get(1)).longValue();
            long retrySeconds = Math.max(1L, (long) Math.ceil(retryMs / 1000.0));
            throw new RateLimitExceededException(
                    "Rate limit exceeded: max " + maxAttempts + " messages per " + properties.windowSeconds() + " seconds",
                    retrySeconds
            );
        }
    }
}

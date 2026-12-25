package com.krikbuzz.live.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.realtime")
public record RealtimeProperties(
        boolean outboxEnabled,
        long outboxPollIntervalMs,
        long reconcileIntervalMs,
        int replayBatchSize,
        int sessionQueueCapacity,
        long heartbeatIntervalMs,
        boolean redisEnabled,
        String redisChannelPrefix
) {
}

package com.krikbuzz.live.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(
        String provider,
        String apiKey,
        String model,
        long timeoutMs,
        String geminiBaseUrl,
        String groqBaseUrl,
        boolean workersEnabled,
        long workerPollIntervalMs,
        int workerBatchSize,
        int maxJobAttempts
) {
}

package com.krikbuzz.live.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.chat")
public record ChatProperties(
        int maxAttemptsPerWindow,
        int windowSeconds,
        String rateLimiterMode
) {
}

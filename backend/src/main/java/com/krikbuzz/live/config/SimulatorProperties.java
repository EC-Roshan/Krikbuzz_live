package com.krikbuzz.live.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.simulator")
public record SimulatorProperties(
        boolean enabled,
        long intervalMs
) {
}

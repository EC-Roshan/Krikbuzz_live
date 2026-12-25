package com.krikbuzz.live.chat;

import java.util.UUID;

public interface ChatRateLimiter {
    void checkAndConsume(String matchId, UUID userId);
}

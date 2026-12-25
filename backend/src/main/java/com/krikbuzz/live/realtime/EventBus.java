package com.krikbuzz.live.realtime;

public interface EventBus {
    void publish(String matchId, String eventType, String payloadJson);
}

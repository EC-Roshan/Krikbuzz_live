package com.krikbuzz.live.realtime;

import com.krikbuzz.live.config.RealtimeProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(MatchWebSocketHandler.class);

    private final ReplayCoordinator replayCoordinator;
    private final MatchSessionRegistry registry;
    private final RealtimeProperties properties;

    public MatchWebSocketHandler(
            ReplayCoordinator replayCoordinator,
            MatchSessionRegistry registry,
            RealtimeProperties properties
    ) {
        this.replayCoordinator = replayCoordinator;
        this.registry = registry;
        this.properties = properties;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String matchId = (String) session.getAttributes().get(MatchHandshakeInterceptor.ATTR_MATCH_ID);
        Long since = (Long) session.getAttributes().get(MatchHandshakeInterceptor.ATTR_SINCE);
        if (matchId == null || since == null) {
            closeQuietly(session, CloseStatus.BAD_DATA);
            return;
        }
        ClientSession clientSession = new ClientSession(
                new ClientSession.WebSocketSessionTransport(session),
                matchId,
                since,
                properties.sessionQueueCapacity()
        );
        replayCoordinator.startReplay(clientSession, since);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        // Clients cannot generate or modify deliveries over WebSocket; inbound messages are ignored.
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("WebSocket transport error for session {}", session.getId(), exception);
        cleanup(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        cleanup(session);
    }

    private void cleanup(WebSocketSession session) {
        ClientSession existing = registry.findById(session.getId());
        if (existing != null) {
            registry.unregister(existing);
        }
    }

    private void closeQuietly(WebSocketSession session, CloseStatus status) {
        try {
            if (session.isOpen()) {
                session.close(status);
            }
        } catch (Exception ignored) {
        }
    }
}

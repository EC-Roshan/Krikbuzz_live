package com.krikbuzz.live.realtime;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;

@Component
public class SessionWriter {

    private static final Logger log = LoggerFactory.getLogger(SessionWriter.class);
    public static final CloseStatus SLOW_CONSUMER_CLOSE =
            CloseStatus.POLICY_VIOLATION.withReason("SLOW_CONSUMER_RECONNECT_FROM_LAST_SEQ");

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final MatchSessionRegistry registry;
    private final RealtimeMetrics metrics;

    public SessionWriter(MatchSessionRegistry registry, RealtimeMetrics metrics) {
        this.registry = registry;
        this.metrics = metrics;
    }

    public boolean enqueueAndSchedule(ClientSession session, String payloadJson) {
        if (!session.enqueueOutbound(payloadJson)) {
            metrics.recordQueueOverflow();
            log.warn("Outbound queue overflow for session {} on match {}; closing slow consumer",
                    session.getId(), session.getMatchId());
            registry.unregister(session);
            try {
                if (session.getTransport().isOpen()) {
                    session.getTransport().close(SLOW_CONSUMER_CLOSE);
                }
            } catch (IOException ex) {
                log.debug("Error closing slow consumer session {}", session.getId(), ex);
            }
            return false;
        }
        scheduleDrain(session);
        return true;
    }

    public void scheduleDrain(ClientSession session) {
        if (session.tryScheduleDrain()) {
            executor.submit(() -> drainLoop(session));
        }
    }

    private void drainLoop(ClientSession session) {
        try {
            while (session.getState() != ClientSession.SessionState.CLOSED && session.getTransport().isOpen()) {
                String msg = session.pollOutbound();
                if (msg == null) {
                    break;
                }
                session.getTransport().sendText(msg);
            }
        } catch (Exception ex) {
            log.debug("Write failed for session {}, closing", session.getId(), ex);
            registry.unregister(session);
        } finally {
            session.finishDrain();
            if (session.getState() != ClientSession.SessionState.CLOSED
                    && session.hasPendingOutbound()
                    && session.getTransport().isOpen()) {
                scheduleDrain(session);
            }
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}

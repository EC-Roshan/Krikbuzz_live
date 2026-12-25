package com.krikbuzz.live.realtime;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MatchSessionRegistry {

    private static final Logger log = LoggerFactory.getLogger(MatchSessionRegistry.class);

    private final ConcurrentHashMap<String, Set<ClientSession>> sessionsByMatch = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ClientSession> sessionsById = new ConcurrentHashMap<>();
    private final RealtimeMetrics metrics;

    public MatchSessionRegistry(RealtimeMetrics metrics) {
        this.metrics = metrics;
    }

    public void register(ClientSession session) {
        sessionsById.put(session.getId(), session);
        sessionsByMatch.computeIfAbsent(session.getMatchId(), k -> ConcurrentHashMap.newKeySet()).add(session);
        metrics.setActiveSessions(sessionsById.size());
    }

    public void unregister(ClientSession session) {
        session.markClosed();
        sessionsById.remove(session.getId());
        Set<ClientSession> set = sessionsByMatch.get(session.getMatchId());
        if (set != null) {
            set.remove(session);
            if (set.isEmpty()) {
                sessionsByMatch.remove(session.getMatchId(), set);
            }
        }
        metrics.setActiveSessions(sessionsById.size());
    }

    public ClientSession findById(String sessionId) {
        return sessionsById.get(sessionId);
    }

    public Collection<ClientSession> sessionsFor(String matchId) {
        Set<ClientSession> set = sessionsByMatch.get(matchId);
        return set == null ? Collections.emptyList() : Set.copyOf(set);
    }

    public Set<String> activeMatchIds() {
        return Set.copyOf(sessionsByMatch.keySet());
    }

    public int totalSessions() {
        return sessionsById.size();
    }

    @Scheduled(fixedDelayString = "${app.realtime.heartbeat-interval-ms:25000}")
    public void sendHeartbeatsAndCleanup() {
        for (ClientSession session : sessionsById.values()) {
            if (!session.getTransport().isOpen()) {
                unregister(session);
                continue;
            }
            try {
                session.getTransport().sendPing();
            } catch (Exception ex) {
                log.debug("Heartbeat failed for session {}, cleaning up", session.getId());
                unregister(session);
            }
        }
    }
}

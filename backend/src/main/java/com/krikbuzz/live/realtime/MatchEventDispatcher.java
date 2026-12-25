package com.krikbuzz.live.realtime;

import com.krikbuzz.live.config.RealtimeProperties;
import com.krikbuzz.live.match.MatchDtos.BallDto;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class MatchEventDispatcher {

    private final MatchSessionRegistry registry;
    private final SessionWriter sessionWriter;
    private final BallHistoryReader ballHistoryReader;
    private final RealtimeProperties properties;
    private final RealtimeMetrics metrics;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public MatchEventDispatcher(
            MatchSessionRegistry registry,
            SessionWriter sessionWriter,
            BallHistoryReader ballHistoryReader,
            RealtimeProperties properties,
            RealtimeMetrics metrics,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.registry = registry;
        this.sessionWriter = sessionWriter;
        this.ballHistoryReader = ballHistoryReader;
        this.properties = properties;
        this.metrics = metrics;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public void dispatchBall(BallDto ball) {
        var sessions = registry.sessionsFor(ball.matchId());
        if (sessions.isEmpty()) {
            return;
        }

        if (ball.committedAt() != null) {
            long lagMs = Duration.between(ball.committedAt(), clock.instant()).toMillis();
            metrics.recordPublishLagMs(lagMs);
        }

        // Serialize once for all connected clients
        String payloadJson = objectMapper.writeValueAsString(ball);

        for (ClientSession session : sessions) {
            deliverToSession(session, ball, payloadJson);
        }
    }

    public void dispatchNonBallEvent(String matchId, String payloadJson) {
        var sessions = registry.sessionsFor(matchId);
        if (sessions.isEmpty()) {
            return;
        }
        for (ClientSession session : sessions) {
            synchronized (session.getStateLock()) {
                if (session.getState() == ClientSession.SessionState.LIVE) {
                    sessionWriter.enqueueAndSchedule(session, payloadJson);
                }
            }
        }
    }

    private void deliverToSession(ClientSession session, BallDto ball, String payloadJson) {
        long gapFrom = -1;
        boolean bufferOverflow = false;
        synchronized (session.getStateLock()) {
            switch (session.getState()) {
                case CLOSED -> {
                    return;
                }
                case REPLAY -> {
                    if (!session.bufferDuringReplay(ball)) {
                        bufferOverflow = true;
                    } else {
                        return;
                    }
                }
                case LIVE -> {
                    long lastSent = session.getLastSentSeq();
                    if (ball.seq() <= lastSent) {
                        metrics.recordDuplicate();
                        return;
                    }
                    if (ball.seq() == lastSent + 1) {
                        if (sessionWriter.enqueueAndSchedule(session, payloadJson)) {
                            session.setLastSentSeq(ball.seq());
                            metrics.recordDelivered();
                        }
                        return;
                    }
                    gapFrom = lastSent;
                }
            }
        }
        if (bufferOverflow) {
            metrics.recordQueueOverflow();
            registry.unregister(session);
            try {
                if (session.getTransport().isOpen()) {
                    session.getTransport().close(SessionWriter.SLOW_CONSUMER_CLOSE);
                }
            } catch (Exception ignored) {
            }
            return;
        }

        // Out-of-order / gap detected: fetch missing committed balls from PostgreSQL outside lock
        metrics.recordReplayGap();
        List<BallDto> missing = ballHistoryReader.readRangeInBatches(
                ball.matchId(),
                gapFrom,
                ball.seq() - 1,
                properties.replayBatchSize()
        );

        synchronized (session.getStateLock()) {
            if (session.getState() != ClientSession.SessionState.LIVE) {
                if (session.getState() == ClientSession.SessionState.REPLAY) {
                    session.bufferDuringReplay(ball);
                }
                return;
            }
            for (BallDto m : missing) {
                if (m.seq() > session.getLastSentSeq()) {
                    String mJson = objectMapper.writeValueAsString(m);
                    if (!sessionWriter.enqueueAndSchedule(session, mJson)) {
                        return;
                    }
                    session.setLastSentSeq(m.seq());
                    metrics.recordDelivered();
                }
            }
            if (ball.seq() == session.getLastSentSeq() + 1) {
                if (sessionWriter.enqueueAndSchedule(session, payloadJson)) {
                    session.setLastSentSeq(ball.seq());
                    metrics.recordDelivered();
                }
            } else if (ball.seq() <= session.getLastSentSeq()) {
                metrics.recordDuplicate();
            }
        }
    }
}

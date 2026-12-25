package com.krikbuzz.live.realtime;

import com.krikbuzz.live.config.RealtimeProperties;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchDtos.BallDto;
import com.krikbuzz.live.match.MatchRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class ReplayCoordinator {

    private final MatchRepository matchRepository;
    private final BallHistoryReader ballHistoryReader;
    private final MatchSessionRegistry registry;
    private final SessionWriter sessionWriter;
    private final RealtimeProperties properties;
    private final RealtimeMetrics metrics;
    private final ObjectMapper objectMapper;

    public ReplayCoordinator(
            MatchRepository matchRepository,
            BallHistoryReader ballHistoryReader,
            MatchSessionRegistry registry,
            SessionWriter sessionWriter,
            RealtimeProperties properties,
            RealtimeMetrics metrics,
            ObjectMapper objectMapper
    ) {
        this.matchRepository = matchRepository;
        this.ballHistoryReader = ballHistoryReader;
        this.registry = registry;
        this.sessionWriter = sessionWriter;
        this.properties = properties;
        this.metrics = metrics;
        this.objectMapper = objectMapper;
    }

    public void startReplay(ClientSession session, long since) {
        // 1. Register in REPLAY state first so concurrent live events buffer instead of being missed
        registry.register(session);

        try {
            // 2. Read authoritative committed high-water mark H from PostgreSQL
            Match match = matchRepository.findById(session.getMatchId())
                    .orElseThrow(() -> new IllegalArgumentException("Unknown match: " + session.getMatchId()));
            long highWater = match.getLastSeq();

            // 3. Fetch and enqueue historical balls S < seq <= H in internal batches
            if (highWater > since) {
                List<BallDto> history = ballHistoryReader.readRangeInBatches(
                        session.getMatchId(),
                        since,
                        highWater,
                        properties.replayBatchSize()
                );
                for (BallDto ball : history) {
                    if (!enqueueIfNext(session, ball)) {
                        return;
                    }
                }
            }

            // 4. Drain buffered live events, repair any gaps from PostgreSQL, and transition atomically to LIVE
            while (session.getState() != ClientSession.SessionState.CLOSED) {
                BallDto nextBuffered;
                long expectedNext;
                synchronized (session.getStateLock()) {
                    if (session.getState() == ClientSession.SessionState.CLOSED) {
                        return;
                    }
                    nextBuffered = session.peekReplayBuffer();
                    if (nextBuffered == null) {
                        session.transitionToLive();
                        return;
                    }
                    expectedNext = session.getLastSentSeq() + 1;
                    if (nextBuffered.seq() <= session.getLastSentSeq()) {
                        session.pollReplayBuffer();
                        metrics.recordDuplicate();
                        continue;
                    }
                    if (nextBuffered.seq() == expectedNext) {
                        session.pollReplayBuffer();
                        if (!enqueueLocked(session, nextBuffered)) {
                            return;
                        }
                        continue;
                    }
                }

                // Gap detected: nextBuffered.seq() > expectedNext; fetch missing range outside lock
                metrics.recordReplayGap();
                List<BallDto> missing = ballHistoryReader.readRangeInBatches(
                        session.getMatchId(),
                        expectedNext - 1,
                        nextBuffered.seq() - 1,
                        properties.replayBatchSize()
                );
                for (BallDto gapBall : missing) {
                    if (!enqueueIfNext(session, gapBall)) {
                        return;
                    }
                }
            }
        } catch (Exception ex) {
            registry.unregister(session);
            throw ex;
        }
    }

    private boolean enqueueIfNext(ClientSession session, BallDto ball) {
        synchronized (session.getStateLock()) {
            if (session.getState() == ClientSession.SessionState.CLOSED) {
                return false;
            }
            if (ball.seq() <= session.getLastSentSeq()) {
                metrics.recordDuplicate();
                return true;
            }
            return enqueueLocked(session, ball);
        }
    }

    private boolean enqueueLocked(ClientSession session, BallDto ball) {
        String json = objectMapper.writeValueAsString(ball);
        if (!sessionWriter.enqueueAndSchedule(session, json)) {
            return false;
        }
        session.setLastSentSeq(ball.seq());
        metrics.recordDelivered();
        return true;
    }
}

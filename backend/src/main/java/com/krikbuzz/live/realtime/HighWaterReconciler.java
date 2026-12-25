package com.krikbuzz.live.realtime;

import com.krikbuzz.live.config.RealtimeProperties;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchDtos.BallDto;
import com.krikbuzz.live.match.MatchRepository;
import java.util.List;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class HighWaterReconciler {

    private final MatchSessionRegistry registry;
    private final MatchRepository matchRepository;
    private final BallHistoryReader ballHistoryReader;
    private final MatchEventDispatcher dispatcher;
    private final RealtimeProperties properties;

    public HighWaterReconciler(
            MatchSessionRegistry registry,
            MatchRepository matchRepository,
            BallHistoryReader ballHistoryReader,
            MatchEventDispatcher dispatcher,
            RealtimeProperties properties
    ) {
        this.registry = registry;
        this.matchRepository = matchRepository;
        this.ballHistoryReader = ballHistoryReader;
        this.dispatcher = dispatcher;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${app.realtime.reconcile-interval-ms:2000}")
    public void reconcileActiveMatches() {
        for (String matchId : registry.activeMatchIds()) {
            Match match = matchRepository.findById(matchId).orElse(null);
            if (match == null) {
                continue;
            }
            long highWater = match.getLastSeq();
            long minSent = Long.MAX_VALUE;
            boolean hasLaggingLiveSession = false;

            for (ClientSession session : registry.sessionsFor(matchId)) {
                if (session.getState() == ClientSession.SessionState.LIVE && session.getLastSentSeq() < highWater) {
                    hasLaggingLiveSession = true;
                    minSent = Math.min(minSent, session.getLastSentSeq());
                }
            }

            if (hasLaggingLiveSession) {
                List<BallDto> missing = ballHistoryReader.readRangeInBatches(
                        matchId,
                        minSent,
                        highWater,
                        properties.replayBatchSize()
                );
                for (BallDto ball : missing) {
                    dispatcher.dispatchBall(ball);
                }
            }
        }
    }
}

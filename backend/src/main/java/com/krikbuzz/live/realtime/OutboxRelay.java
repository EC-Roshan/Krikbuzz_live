package com.krikbuzz.live.realtime;

import com.krikbuzz.live.config.RealtimeProperties;
import com.krikbuzz.live.match.MatchDtos.BallDto;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxClaimService claimService;
    private final MatchEventDispatcher dispatcher;
    private final EventBus eventBus;
    private final RealtimeProperties properties;
    private final ObjectMapper objectMapper;

    public OutboxRelay(
            OutboxClaimService claimService,
            MatchEventDispatcher dispatcher,
            EventBus eventBus,
            RealtimeProperties properties,
            ObjectMapper objectMapper
    ) {
        this.claimService = claimService;
        this.dispatcher = dispatcher;
        this.eventBus = eventBus;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Scheduled(fixedDelayString = "${app.realtime.outbox-poll-interval-ms:150}")
    public void scheduledPoll() {
        if (!properties.outboxEnabled()) {
            return;
        }
        pollAndPublish();
    }

    public int pollAndPublish() {
        List<OutboxEvent> claimed = claimService.claimDueBatch(50);
        int publishedCount = 0;

        for (OutboxEvent event : claimed) {
            try {
                String payloadJson = objectMapper.writeValueAsString(event.getPayload());
                if ("BALL".equals(event.getEventType())) {
                    BallDto ball = objectMapper.convertValue(event.getPayload(), BallDto.class);
                    dispatcher.dispatchBall(ball);
                } else {
                    dispatcher.dispatchNonBallEvent(event.getMatchId(), payloadJson);
                }
                eventBus.publish(event.getMatchId(), event.getEventType(), payloadJson);
                claimService.markPublished(event.getId());
                publishedCount++;
            } catch (Exception ex) {
                log.warn("Outbox publish failed for event {} (attempt {})", event.getId(), event.getAttempts(), ex);
                claimService.markRetry(event.getId(), event.getAttempts());
            }
        }
        return publishedCount;
    }
}

package com.krikbuzz.live.prediction;

import com.krikbuzz.live.leaderboard.LeaderboardDtos.LeaderboardEntryDto;
import com.krikbuzz.live.leaderboard.LeaderboardDtos.LeaderboardEventDto;
import com.krikbuzz.live.leaderboard.LeaderboardService;
import com.krikbuzz.live.match.Over;
import com.krikbuzz.live.realtime.OutboxEvent;
import com.krikbuzz.live.realtime.OutboxEventRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class PredictionSettlementService {

    private final PredictionRepository predictionRepository;
    private final PredictionPointsRepository pointsRepository;
    private final PredictionScoringEngine scoringEngine;
    private final LeaderboardService leaderboardService;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public PredictionSettlementService(
            PredictionRepository predictionRepository,
            PredictionPointsRepository pointsRepository,
            PredictionScoringEngine scoringEngine,
            LeaderboardService leaderboardService,
            OutboxEventRepository outboxEventRepository,
            ObjectMapper objectMapper
    ) {
        this.predictionRepository = predictionRepository;
        this.pointsRepository = pointsRepository;
        this.scoringEngine = scoringEngine;
        this.leaderboardService = leaderboardService;
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void settleCompletedOver(String matchId, UUID cycleId, Over completedOver, Instant now) {
        List<Prediction> pending = predictionRepository.findByOverIdAndStatus(
                completedOver.getId(), PredictionStatus.PENDING);

        if (pending.isEmpty()) {
            return;
        }

        for (Prediction prediction : pending) {
            PredictionBucket bucket = PredictionBucket.fromCode(prediction.getBucket());
            int awarded = scoringEngine.score(bucket, completedOver.getRuns());

            prediction.setStatus(PredictionStatus.RESOLVED);
            prediction.setPoints((short) awarded);
            prediction.setSettledAt(now);
            predictionRepository.save(prediction);

            if (!pointsRepository.existsByPredictionId(prediction.getId())) {
                pointsRepository.save(new PredictionPoints(
                        UUID.randomUUID(),
                        prediction.getId(),
                        prediction.getUserId(),
                        cycleId,
                        (short) awarded,
                        now
                ));
            }
        }
        pointsRepository.flush();

        List<LeaderboardEntryDto> entries = leaderboardService.buildEntriesForCycle(cycleId);
        UUID eventId = UUID.randomUUID();
        LeaderboardEventDto eventDto = LeaderboardEventDto.of(eventId, matchId, cycleId, entries);
        Map<String, Object> payload = objectMapper.convertValue(eventDto, new TypeReference<>() {});

        outboxEventRepository.save(new OutboxEvent(
                UUID.randomUUID(),
                matchId,
                null, // Non-ball event: never allocates a ball seq
                "LEADERBOARD",
                eventId,
                payload,
                now
        ));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void voidOversPredictions(List<Over> voidedOvers, Instant now) {
        if (voidedOvers == null || voidedOvers.isEmpty()) {
            return;
        }
        List<UUID> overIds = voidedOvers.stream().map(Over::getId).toList();
        List<Prediction> pending = predictionRepository.findByOverIdInAndStatus(overIds, PredictionStatus.PENDING);
        for (Prediction prediction : pending) {
            prediction.setStatus(PredictionStatus.VOID);
            prediction.setPoints(null);
            prediction.setSettledAt(now);
        }
        if (!pending.isEmpty()) {
            predictionRepository.saveAll(pending);
        }
    }
}

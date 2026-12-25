package com.krikbuzz.live.prediction;

import com.krikbuzz.live.exception.ConflictException;
import com.krikbuzz.live.exception.NotFoundException;
import com.krikbuzz.live.match.Innings;
import com.krikbuzz.live.match.InningsRepository;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.match.Over;
import com.krikbuzz.live.match.OverRepository;
import com.krikbuzz.live.prediction.PredictionDtos.PredictionRequest;
import com.krikbuzz.live.prediction.PredictionDtos.PredictionResponse;
import java.time.Clock;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PredictionService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final OverRepository overRepository;
    private final PredictionRepository predictionRepository;
    private final Clock clock;

    public PredictionService(
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            OverRepository overRepository,
            PredictionRepository predictionRepository,
            Clock clock
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.overRepository = overRepository;
        this.predictionRepository = predictionRepository;
        this.clock = clock;
    }

    @Transactional
    public PredictionResponse submitPrediction(String matchId, UUID userId, PredictionRequest request) {
        PredictionBucket bucket = PredictionBucket.fromCode(request.bucket());

        // 1. Lock match row first (consistent lock order: matches -> overs)
        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new NotFoundException("MATCH_NOT_FOUND", "Match not found: " + matchId));

        UUID cycleId = match.getCurrentCycleId();
        if (cycleId == null) {
            throw new ConflictException("NO_ACTIVE_CYCLE", "Match has no active cycle");
        }
        if (request.cycleId() != null && !request.cycleId().equals(cycleId)) {
            throw new ConflictException("STALE_CYCLE", "Submitted cycleId does not match active cycle");
        }

        Innings innings = inningsRepository.findByCycleIdAndStatus(cycleId, "LIVE")
                .orElseThrow(() -> new ConflictException("NO_ACTIVE_INNINGS", "No live innings is currently active"));

        if (innings.getInningsNo() != request.innings()) {
            throw new ConflictException("INNINGS_NOT_ELIGIBLE", "Requested innings is not currently active");
        }

        // 2. Lock target over row
        Over targetOver = overRepository.findByInningsIdAndOverNumberForUpdate(
                        innings.getId(), request.over().shortValue())
                .orElseThrow(() -> new ConflictException(
                        "OVER_NOT_ELIGIBLE", "Over " + request.over() + " is not open for prediction"));

        if (!"OPEN".equals(targetOver.getStatus())) {
            throw new ConflictException(
                    "PREDICTION_LOCKED", "Over " + request.over() + " is already locked or completed");
        }

        Over nearestOpen = overRepository.findFirstByInningsIdAndStatusOrderByOverNumberAsc(innings.getId(), "OPEN")
                .orElseThrow(() -> new ConflictException("NO_OPEN_OVER", "No open prediction over available"));
        if (!nearestOpen.getId().equals(targetOver.getId())) {
            throw new ConflictException(
                    "OVER_NOT_ELIGIBLE", "Predictions are only accepted for the next eligible over (" + nearestOpen.getOverNumber() + ")");
        }

        if (predictionRepository.existsByUserIdAndOverId(userId, targetOver.getId())) {
            throw new ConflictException("DUPLICATE_PREDICTION", "You have already predicted this over");
        }

        Prediction prediction = new Prediction(
                UUID.randomUUID(),
                userId,
                cycleId,
                innings.getId(),
                targetOver.getId(),
                bucket.code(),
                clock.instant()
        );

        try {
            Prediction saved = predictionRepository.saveAndFlush(prediction);
            return new PredictionResponse(
                    saved.getId(),
                    saved.getCycleId(),
                    innings.getInningsNo(),
                    targetOver.getOverNumber(),
                    saved.getBucket(),
                    saved.getStatus().name(),
                    saved.getPoints()
            );
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("DUPLICATE_PREDICTION", "You have already predicted this over");
        }
    }
}

package com.krikbuzz.live.prediction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.krikbuzz.live.exception.ConflictException;
import com.krikbuzz.live.leaderboard.LeaderboardDtos.LeaderboardEntryDto;
import com.krikbuzz.live.leaderboard.LeaderboardService;
import com.krikbuzz.live.match.Innings;
import com.krikbuzz.live.match.InningsRepository;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.match.Over;
import com.krikbuzz.live.match.OverRepository;
import com.krikbuzz.live.prediction.PredictionDtos.PredictionRequest;
import com.krikbuzz.live.realtime.OutboxEvent;
import com.krikbuzz.live.realtime.OutboxEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class PredictionAndLeaderboardUnitTest {

    private MatchRepository matchRepository;
    private InningsRepository inningsRepository;
    private OverRepository overRepository;
    private PredictionRepository predictionRepository;
    private PredictionPointsRepository pointsRepository;
    private LeaderboardService leaderboardService;
    private OutboxEventRepository outboxEventRepository;
    private PredictionService predictionService;
    private PredictionSettlementService settlementService;
    private Clock clock;

    @BeforeEach
    void setUp() {
        matchRepository = mock(MatchRepository.class);
        inningsRepository = mock(InningsRepository.class);
        overRepository = mock(OverRepository.class);
        predictionRepository = mock(PredictionRepository.class);
        pointsRepository = mock(PredictionPointsRepository.class);
        leaderboardService = mock(LeaderboardService.class);
        outboxEventRepository = mock(OutboxEventRepository.class);
        clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);

        predictionService = new PredictionService(
                matchRepository, inningsRepository, overRepository, predictionRepository, clock
        );
        settlementService = new PredictionSettlementService(
                predictionRepository,
                pointsRepository,
                new PredictionScoringEngine(),
                leaderboardService,
                outboxEventRepository,
                new ObjectMapper()
        );
    }

    @Test
    void rejectsLockedOverDuplicateAndStaleCycle() {
        UUID cycleId = UUID.randomUUID();
        UUID inningsId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Match match = mock(Match.class);
        when(match.getCurrentCycleId()).thenReturn(cycleId);
        when(matchRepository.findByIdForUpdate("demo")).thenReturn(Optional.of(match));

        // Stale cycle
        assertThatThrownBy(() -> predictionService.submitPrediction(
                "demo", userId, new PredictionRequest(1, 2, "6-10", UUID.randomUUID())))
                .isInstanceOf(ConflictException.class);

        Innings innings = mock(Innings.class);
        when(innings.getId()).thenReturn(inningsId);
        when(innings.getInningsNo()).thenReturn((short) 1);
        when(inningsRepository.findByCycleIdAndStatus(cycleId, "LIVE")).thenReturn(Optional.of(innings));

        // Locked over
        Over lockedOver = new Over(UUID.randomUUID(), inningsId, (short) 2, "LOCKED");
        when(overRepository.findByInningsIdAndOverNumberForUpdate(inningsId, (short) 2))
                .thenReturn(Optional.of(lockedOver));
        assertThatThrownBy(() -> predictionService.submitPrediction(
                "demo", userId, new PredictionRequest(1, 2, "6-10", cycleId)))
                .isInstanceOf(ConflictException.class);

        // Duplicate prediction on OPEN over
        Over openOver = new Over(UUID.randomUUID(), inningsId, (short) 3, "OPEN");
        when(overRepository.findByInningsIdAndOverNumberForUpdate(inningsId, (short) 3))
                .thenReturn(Optional.of(openOver));
        when(overRepository.findFirstByInningsIdAndStatusOrderByOverNumberAsc(inningsId, "OPEN"))
                .thenReturn(Optional.of(openOver));
        when(predictionRepository.existsByUserIdAndOverId(userId, openOver.getId())).thenReturn(true);

        assertThatThrownBy(() -> predictionService.submitPrediction(
                "demo", userId, new PredictionRequest(1, 3, "6-10", cycleId)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void settlesCompletedOverIdempotentlyAndVoidsIncompleteOvers() {
        UUID cycleId = UUID.randomUUID();
        UUID inningsId = UUID.randomUUID();
        Over over = new Over(UUID.randomUUID(), inningsId, (short) 4, "RESOLVED");
        over.setRuns(8); // includes extras -> bucket 6-10

        Prediction p1 = new Prediction(UUID.randomUUID(), UUID.randomUUID(), cycleId, inningsId, over.getId(), "6-10", clock.instant());
        Prediction p2 = new Prediction(UUID.randomUUID(), UUID.randomUUID(), cycleId, inningsId, over.getId(), "0-5", clock.instant());

        when(predictionRepository.findByOverIdAndStatus(over.getId(), PredictionStatus.PENDING))
                .thenReturn(List.of(p1, p2));
        when(pointsRepository.existsByPredictionId(p1.getId())).thenReturn(false);
        when(pointsRepository.existsByPredictionId(p2.getId())).thenReturn(true); // already settled retry
        when(leaderboardService.buildEntriesForCycle(cycleId)).thenReturn(List.of());

        settlementService.settleCompletedOver("demo", cycleId, over, clock.instant());

        assertThat(p1.getStatus()).isEqualTo(PredictionStatus.RESOLVED);
        assertThat(p1.getPoints()).isEqualTo((short) 10);
        assertThat(p2.getPoints()).isEqualTo((short) 3);
        verify(pointsRepository, times(1)).save(any(PredictionPoints.class));
        verify(outboxEventRepository, times(1)).save(any(OutboxEvent.class));

        // Void incomplete over predictions
        Over voidOver = new Over(UUID.randomUUID(), inningsId, (short) 5, "VOID");
        Prediction pVoid = new Prediction(UUID.randomUUID(), UUID.randomUUID(), cycleId, inningsId, voidOver.getId(), "11+", clock.instant());
        when(predictionRepository.findByOverIdInAndStatus(List.of(voidOver.getId()), PredictionStatus.PENDING))
                .thenReturn(List.of(pVoid));

        clearInvocations(pointsRepository);
        settlementService.voidOversPredictions(List.of(voidOver), clock.instant());
        assertThat(pVoid.getStatus()).isEqualTo(PredictionStatus.VOID);
        assertThat(pVoid.getPoints()).isNull();
        verifyNoInteractions(pointsRepository);
    }

    @Test
    void computesDeterministicCompetitionRankingsWithTies() {
        UUID u1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID u2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID u3 = UUID.fromString("00000000-0000-0000-0000-000000000003");
        UUID u4 = UUID.fromString("00000000-0000-0000-0000-000000000004");

        List<Object[]> rows = List.of(
                new Object[]{u1, "Alice", 20L},
                new Object[]{u2, "Bob", 20L},
                new Object[]{u3, "Charlie", 10L},
                new Object[]{u4, "Dave", 3L}
        );

        List<LeaderboardEntryDto> ranked = LeaderboardService.rankRows(rows);
        assertThat(ranked).extracting(LeaderboardEntryDto::rank).containsExactly(1, 1, 3, 4);
        assertThat(ranked).extracting(LeaderboardEntryDto::name).containsExactly("Alice", "Bob", "Charlie", "Dave");
    }
}

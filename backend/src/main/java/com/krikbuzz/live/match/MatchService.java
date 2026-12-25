package com.krikbuzz.live.match;

import com.krikbuzz.live.ai.AiJob;
import com.krikbuzz.live.ai.AiJobRepository;
import com.krikbuzz.live.config.SimulatorProperties;
import com.krikbuzz.live.exception.NotFoundException;
import com.krikbuzz.live.exception.ValidationException;
import com.krikbuzz.live.prediction.PredictionSettlementService;
import com.krikbuzz.live.match.MatchDtos.BallDto;
import com.krikbuzz.live.match.MatchDtos.BallsResponse;
import com.krikbuzz.live.match.MatchDtos.BatterStatDto;
import com.krikbuzz.live.match.MatchDtos.BowlerStatDto;
import com.krikbuzz.live.match.MatchDtos.InningsScorecardDto;
import com.krikbuzz.live.match.MatchDtos.MatchSummaryDto;
import com.krikbuzz.live.match.MatchDtos.MatchesResponse;
import com.krikbuzz.live.match.MatchDtos.NextPredictionDto;
import com.krikbuzz.live.match.MatchDtos.ScorecardResponse;
import com.krikbuzz.live.match.MatchDtos.TeamDto;
import com.krikbuzz.live.realtime.OutboxEvent;
import com.krikbuzz.live.realtime.OutboxEventRepository;
import com.krikbuzz.live.scoring.DeliveryCommand;
import com.krikbuzz.live.scoring.DeliveryOutcome;
import com.krikbuzz.live.scoring.ScoreState;
import com.krikbuzz.live.scoring.ScoringEngine;
import com.krikbuzz.live.simulator.ScenarioGenerator;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class MatchService {

    public static final String DEMO_MATCH_ID = "demo";

    private final MatchRepository matchRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final MatchCycleRepository cycleRepository;
    private final InningsRepository inningsRepository;
    private final OverRepository overRepository;
    private final BallRepository ballRepository;
    private final PlayerInningsStatsRepository statsRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final AiJobRepository aiJobRepository;
    private final PredictionSettlementService predictionSettlementService;
    private final ScoringEngine scoringEngine;
    private final ScenarioGenerator scenarioGenerator;
    private final SimulatorProperties simulatorProperties;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public MatchService(
            MatchRepository matchRepository,
            TeamRepository teamRepository,
            PlayerRepository playerRepository,
            MatchCycleRepository cycleRepository,
            InningsRepository inningsRepository,
            OverRepository overRepository,
            BallRepository ballRepository,
            PlayerInningsStatsRepository statsRepository,
            OutboxEventRepository outboxEventRepository,
            AiJobRepository aiJobRepository,
            PredictionSettlementService predictionSettlementService,
            ScoringEngine scoringEngine,
            ScenarioGenerator scenarioGenerator,
            SimulatorProperties simulatorProperties,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.matchRepository = matchRepository;
        this.teamRepository = teamRepository;
        this.playerRepository = playerRepository;
        this.cycleRepository = cycleRepository;
        this.inningsRepository = inningsRepository;
        this.overRepository = overRepository;
        this.ballRepository = ballRepository;
        this.statsRepository = statsRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.aiJobRepository = aiJobRepository;
        this.predictionSettlementService = predictionSettlementService;
        this.scoringEngine = scoringEngine;
        this.scenarioGenerator = scenarioGenerator;
        this.simulatorProperties = simulatorProperties;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public void ensureDemoMatchInitialized() {
        Match match = matchRepository.findByIdForUpdate(DEMO_MATCH_ID)
                .orElseThrow(() -> new NotFoundException("MATCH_NOT_FOUND", "Demo match not found"));
        if (match.getCurrentCycleId() == null) {
            initializeNewCycle(match, 1L, clock.instant());
        }
    }

    @Transactional
    public Optional<BallDto> advanceMatch(String matchId, DeliveryCommand overrideCommand, boolean enforceDueSlot) {
        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new NotFoundException("MATCH_NOT_FOUND", "Match not found: " + matchId));

        Instant now = clock.instant();
        if (enforceDueSlot && match.getNextDueAt() != null && now.isBefore(match.getNextDueAt())) {
            return Optional.empty();
        }

        MatchCycle cycle = match.getCurrentCycleId() == null
                ? initializeNewCycle(match, 1L, now)
                : cycleRepository.findById(match.getCurrentCycleId())
                        .orElseGet(() -> initializeNewCycle(match, 1L, now));

        Innings innings = inningsRepository.findByCycleIdAndStatus(cycle.getId(), "LIVE")
                .orElseThrow(() -> new IllegalStateException("No live innings found for cycle " + cycle.getId()));

        short currentOverNumber = (short) ((innings.getLegalBalls() / 6) + 1);
        Over currentOver = overRepository.findByInningsIdAndOverNumberForUpdate(innings.getId(), currentOverNumber)
                .orElseThrow(() -> new IllegalStateException("Current over row missing: " + currentOverNumber));

        List<Player> battingSquad = playerRepository.findByTeamIdOrderByBattingOrderAsc(innings.getBattingTeamId());
        List<Player> bowlingSquad = playerRepository.findByTeamIdOrderByBattingOrderAsc(innings.getBowlingTeamId());
        List<UUID> battingOrder = battingSquad.stream().map(Player::getId).toList();
        List<UUID> bowlingRotation = selectBowlingRotation(bowlingSquad);

        int nextBatterIndex = Math.min(battingOrder.size(), innings.getWickets() + 2);
        int currentBowlerIndex = Math.max(0, bowlingRotation.indexOf(innings.getBowlerId()));

        ScoreState beforeState = new ScoreState(
                innings.getInningsNo(),
                innings.getRuns(),
                innings.getWickets(),
                innings.getLegalBalls(),
                innings.getTarget(),
                currentOverNumber,
                currentOver.getLegalCount(),
                currentOver.getRuns(),
                innings.getStrikerId(),
                innings.getNonStrikerId(),
                innings.getBowlerId(),
                nextBatterIndex,
                currentBowlerIndex,
                innings.isFreeHit(),
                "COMPLETED".equals(innings.getStatus()),
                currentOver.getLegalCount() == 6
        );

        DeliveryCommand command = overrideCommand != null
                ? overrideCommand
                : scenarioGenerator.nextDelivery(beforeState);

        DeliveryOutcome outcome = scoringEngine.apply(beforeState, command, battingOrder, bowlingRotation);
        ScoreState afterState = outcome.after();

        long nextSeq = match.getLastSeq() + 1;
        match.setLastSeq(nextSeq);
        long intervalMs = Math.max(100L, simulatorProperties.intervalMs());
        match.setNextDueAt(now.plusMillis(intervalMs));

        if ("OPEN".equals(currentOver.getStatus())) {
            currentOver.setStatus("LOCKED");
            currentOver.setLockedAt(now);
            if (currentOverNumber < ScoringEngine.MAX_OVERS) {
                ensureOverExists(innings.getId(), (short) (currentOverNumber + 1));
            }
        }

        short deliveryNo = (short) (ballRepository.countByOverId(currentOver.getId()) + 1);
        ScoreAfterSnapshot snapshot = new ScoreAfterSnapshot(
                afterState.runs(),
                afterState.wickets(),
                afterState.legalBalls(),
                afterState.oversDisplay(),
                afterState.runRate(),
                afterState.target(),
                afterState.requiredRunRate()
        );

        Ball ball = new Ball(
                UUID.randomUUID(),
                match.getId(),
                cycle.getId(),
                innings.getId(),
                currentOver.getId(),
                nextSeq,
                deliveryNo,
                outcome.legal(),
                afterState.legalBalls(),
                outcome.batterId(),
                outcome.bowlerId(),
                (short) outcome.batRuns(),
                (short) outcome.extras(),
                outcome.extraType().name(),
                outcome.wicket(),
                outcome.dismissalType() != null ? outcome.dismissalType().name() : null,
                snapshot,
                now
        );
        ballRepository.save(ball);

        currentOver.setLegalCount((short) outcome.overLegalCountAfter());
        currentOver.setRuns(outcome.overRunsAfter());
        if (outcome.overCompleted()) {
            currentOver.setStatus("RESOLVED");
            currentOver.setSettledAt(now);
            predictionSettlementService.settleCompletedOver(match.getId(), cycle.getId(), currentOver, now);
        }

        innings.setRuns(afterState.runs());
        innings.setWickets((short) afterState.wickets());
        innings.setLegalBalls(afterState.legalBalls());
        innings.setStrikerId(afterState.strikerId());
        innings.setNonStrikerId(afterState.nonStrikerId());
        innings.setBowlerId(afterState.bowlerId());
        innings.setFreeHit(afterState.freeHit());

        updatePlayerStats(innings.getId(), outcome);

        if (outcome.inningsCompleted()) {
            voidRemainingOvers(innings.getId(), now);
            innings.setStatus("COMPLETED");
            aiJobRepository.save(new AiJob(UUID.randomUUID(), "INNINGS_SUMMARY", innings.getId(), now));

            if (innings.getInningsNo() == 1) {
                int target = innings.getRuns() + 1;
                createInnings(cycle.getId(), (short) 2, cycle.getAwayTeamId(), cycle.getHomeTeamId(), target);
            } else {
                completeCycleAndStartNext(match, cycle, innings, now);
            }
        }

        BallDto ballDto = BallDto.from(ball, innings.getInningsNo(), currentOver.getOverNumber());
        Map<String, Object> payload = objectMapper.convertValue(ballDto, new TypeReference<>() {});
        outboxEventRepository.save(new OutboxEvent(
                UUID.randomUUID(),
                match.getId(),
                nextSeq,
                "BALL",
                UUID.randomUUID(),
                payload,
                now
        ));
        aiJobRepository.save(new AiJob(UUID.randomUUID(), "COMMENTARY", ball.getId(), now));

        return Optional.of(ballDto);
    }

    @Transactional(readOnly = true)
    public MatchesResponse getMatches() {
        List<Match> matches = matchRepository.findAll();
        List<MatchSummaryDto> summaries = new ArrayList<>(matches.size());

        for (Match match : matches) {
            if (match.getCurrentCycleId() == null) {
                continue;
            }
            MatchCycle cycle = cycleRepository.findById(match.getCurrentCycleId()).orElse(null);
            if (cycle == null) {
                continue;
            }
            Innings innings = inningsRepository.findByCycleIdAndStatus(cycle.getId(), "LIVE")
                    .orElseGet(() -> inningsRepository.findByCycleIdOrderByInningsNoAsc(cycle.getId()).stream()
                            .reduce((first, second) -> second).orElse(null));
            if (innings == null) {
                continue;
            }

            Map<UUID, Team> teams = teamRepository.findAllById(
                    List.of(cycle.getHomeTeamId(), cycle.getAwayTeamId())
            ).stream().collect(Collectors.toMap(Team::getId, Function.identity()));

            Team home = teams.get(cycle.getHomeTeamId());
            Team away = teams.get(cycle.getAwayTeamId());
            Team batting = teams.get(innings.getBattingTeamId());
            Team bowling = teams.get(innings.getBowlingTeamId());

            ScoreAfterSnapshot score = new ScoreAfterSnapshot(
                    innings.getRuns(),
                    innings.getWickets(),
                    innings.getLegalBalls(),
                    ScoreState.formatOvers(innings.getLegalBalls()),
                    ScoreState.calculateRunRate(innings.getRuns(), innings.getLegalBalls()),
                    innings.getTarget(),
                    ScoreState.calculateRequiredRunRate(innings.getRuns(), innings.getLegalBalls(), innings.getTarget())
            );

            NextPredictionDto nextPrediction = overRepository
                    .findFirstByInningsIdAndStatusOrderByOverNumberAsc(innings.getId(), "OPEN")
                    .map(over -> new NextPredictionDto(innings.getInningsNo(), over.getOverNumber(), over.getStatus()))
                    .orElse(null);

            summaries.add(new MatchSummaryDto(
                    match.getId(),
                    match.getTitle(),
                    match.getStatus(),
                    cycle.getId(),
                    cycle.getCycleNumber(),
                    innings.getInningsNo(),
                    TeamDto.from(home),
                    TeamDto.from(away),
                    TeamDto.from(batting),
                    TeamDto.from(bowling),
                    score,
                    match.getLastSeq(),
                    nextPrediction
            ));
        }
        return new MatchesResponse(summaries);
    }

    @Transactional(readOnly = true)
    public BallsResponse getBallsSince(String matchId, long since) {
        if (since < 0) {
            throw new ValidationException("INVALID_CURSOR", "since must be a non-negative integer");
        }
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new NotFoundException("MATCH_NOT_FOUND", "Match not found: " + matchId));
        if (since > match.getLastSeq()) {
            throw new ValidationException(
                    "CURSOR_AHEAD",
                    "Requested cursor " + since + " is ahead of current match sequence "
                            + match.getLastSeq() + ". Fetch GET /api/matches to recover."
            );
        }

        List<Ball> balls = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, since);
        if (balls.isEmpty()) {
            return new BallsResponse(List.of());
        }

        Set<UUID> inningsIds = balls.stream().map(Ball::getInningsId).collect(Collectors.toSet());
        Set<UUID> overIds = balls.stream().map(Ball::getOverId).collect(Collectors.toSet());

        Map<UUID, Short> inningsNoMap = inningsRepository.findAllById(inningsIds).stream()
                .collect(Collectors.toMap(Innings::getId, Innings::getInningsNo));
        Map<UUID, Short> overNoMap = overRepository.findAllById(overIds).stream()
                .collect(Collectors.toMap(Over::getId, Over::getOverNumber));

        List<BallDto> dtos = balls.stream()
                .map(b -> BallDto.from(
                        b,
                        inningsNoMap.getOrDefault(b.getInningsId(), (short) 1),
                        overNoMap.getOrDefault(b.getOverId(), (short) 1)
                ))
                .toList();
        return new BallsResponse(dtos);
    }

    @Transactional(readOnly = true)
    public ScorecardResponse getScorecard(String matchId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new NotFoundException("MATCH_NOT_FOUND", "Match not found: " + matchId));

        if (match.getCurrentCycleId() == null) {
            throw new NotFoundException("CYCLE_NOT_FOUND", "Match has no active cycle");
        }

        MatchCycle cycle = cycleRepository.findById(match.getCurrentCycleId())
                .orElseThrow(() -> new NotFoundException("CYCLE_NOT_FOUND", "Match cycle not found"));

        List<Innings> inningsList = inningsRepository.findByCycleIdOrderByInningsNoAsc(cycle.getId());
        Map<UUID, Team> teams = teamRepository.findAllById(
                List.of(cycle.getHomeTeamId(), cycle.getAwayTeamId())
        ).stream().collect(Collectors.toMap(Team::getId, Function.identity()));

        List<InningsScorecardDto> inningsDtos = new ArrayList<>(inningsList.size());
        for (Innings inn : inningsList) {
            List<Player> batPlayers = playerRepository.findByTeamIdOrderByBattingOrderAsc(inn.getBattingTeamId());
            List<Player> bowlPlayers = playerRepository.findByTeamIdOrderByBattingOrderAsc(inn.getBowlingTeamId());
            Map<UUID, PlayerInningsStats> statsMap = statsRepository.findByInningsId(inn.getId()).stream()
                    .collect(Collectors.toMap(PlayerInningsStats::getPlayerId, Function.identity()));

            List<BatterStatDto> batters = new ArrayList<>();
            for (Player p : batPlayers) {
                PlayerInningsStats st = statsMap.get(p.getId());
                if (st == null && !p.getId().equals(inn.getStrikerId()) && !p.getId().equals(inn.getNonStrikerId())) {
                    continue;
                }
                int runs = st != null ? st.getBatRuns() : 0;
                int ballsFaced = st != null ? st.getBatBalls() : 0;
                int fours = st != null ? st.getFours() : 0;
                int sixes = st != null ? st.getSixes() : 0;
                double sr = ballsFaced == 0 ? 0.0 : Math.round((runs * 100.0 / ballsFaced) * 100.0) / 100.0;
                batters.add(new BatterStatDto(
                        p.getId(),
                        p.getName(),
                        p.getBattingOrder(),
                        runs,
                        ballsFaced,
                        fours,
                        sixes,
                        sr,
                        st != null ? st.getDismissal() : null,
                        p.getId().equals(inn.getStrikerId()),
                        p.getId().equals(inn.getNonStrikerId())
                ));
            }

            List<BowlerStatDto> bowlers = new ArrayList<>();
            for (Player p : bowlPlayers) {
                PlayerInningsStats st = statsMap.get(p.getId());
                if (st == null || (st.getBowlLegalBalls() == 0 && st.getBowlRuns() == 0 && !p.getId().equals(inn.getBowlerId()))) {
                    continue;
                }
                int legalBalls = st.getBowlLegalBalls();
                int bowlRuns = st.getBowlRuns();
                double econ = legalBalls == 0 ? 0.0 : Math.round((bowlRuns * 6.0 / legalBalls) * 100.0) / 100.0;
                bowlers.add(new BowlerStatDto(
                        p.getId(),
                        p.getName(),
                        ScoreState.formatOvers(legalBalls),
                        bowlRuns,
                        st.getBowlWickets(),
                        econ,
                        p.getId().equals(inn.getBowlerId())
                ));
            }

            ScoreAfterSnapshot score = new ScoreAfterSnapshot(
                    inn.getRuns(),
                    inn.getWickets(),
                    inn.getLegalBalls(),
                    ScoreState.formatOvers(inn.getLegalBalls()),
                    ScoreState.calculateRunRate(inn.getRuns(), inn.getLegalBalls()),
                    inn.getTarget(),
                    ScoreState.calculateRequiredRunRate(inn.getRuns(), inn.getLegalBalls(), inn.getTarget())
            );

            inningsDtos.add(new InningsScorecardDto(
                    inn.getInningsNo(),
                    inn.getStatus(),
                    TeamDto.from(teams.get(inn.getBattingTeamId())),
                    TeamDto.from(teams.get(inn.getBowlingTeamId())),
                    score,
                    inn.getStrikerId(),
                    inn.getNonStrikerId(),
                    inn.getBowlerId(),
                    inn.isFreeHit(),
                    batters,
                    bowlers
            ));
        }

        return new ScorecardResponse(match.getId(), cycle.getId(), cycle.getCycleNumber(), match.getLastSeq(), inningsDtos);
    }

    private MatchCycle initializeNewCycle(Match match, long cycleNumber, Instant now) {
        List<Team> teams = teamRepository.findAllByOrderByNameAsc();
        if (teams.size() < 2) {
            throw new IllegalStateException("At least two seeded teams are required");
        }
        // Alternate home/away teams on even cycles for variety
        boolean swap = (cycleNumber % 2 == 0);
        Team home = swap ? teams.get(1) : teams.get(0);
        Team away = swap ? teams.get(0) : teams.get(1);

        MatchCycle cycle = new MatchCycle(
                UUID.randomUUID(),
                match.getId(),
                cycleNumber,
                home.getId(),
                away.getId(),
                "LIVE",
                now
        );
        cycleRepository.save(cycle);
        match.setCurrentCycleId(cycle.getId());
        matchRepository.save(match);

        createInnings(cycle.getId(), (short) 1, home.getId(), away.getId(), null);
        return cycle;
    }

    private Innings createInnings(UUID cycleId, short inningsNo, UUID battingTeamId, UUID bowlingTeamId, Integer target) {
        List<Player> batters = playerRepository.findByTeamIdOrderByBattingOrderAsc(battingTeamId);
        List<Player> bowlers = playerRepository.findByTeamIdOrderByBattingOrderAsc(bowlingTeamId);
        List<UUID> bowlingRotation = selectBowlingRotation(bowlers);

        Innings innings = new Innings(
                UUID.randomUUID(),
                cycleId,
                inningsNo,
                battingTeamId,
                bowlingTeamId,
                target,
                batters.get(0).getId(),
                batters.get(1).getId(),
                bowlingRotation.get(0)
        );
        inningsRepository.save(innings);

        // Initialize opener stats and over 1
        statsRepository.save(new PlayerInningsStats(UUID.randomUUID(), innings.getId(), batters.get(0).getId()));
        statsRepository.save(new PlayerInningsStats(UUID.randomUUID(), innings.getId(), batters.get(1).getId()));
        ensureOverExists(innings.getId(), (short) 1);
        return innings;
    }

    private Over ensureOverExists(UUID inningsId, short overNumber) {
        return overRepository.findByInningsIdAndOverNumberForUpdate(inningsId, overNumber)
                .orElseGet(() -> overRepository.save(new Over(UUID.randomUUID(), inningsId, overNumber, "OPEN")));
    }

    private void updatePlayerStats(UUID inningsId, DeliveryOutcome outcome) {
        PlayerInningsStats batterStats = statsRepository.findByInningsIdAndPlayerId(inningsId, outcome.batterId())
                .orElseGet(() -> new PlayerInningsStats(UUID.randomUUID(), inningsId, outcome.batterId()));

        if (!"WIDE".equals(outcome.extraType().name())) {
            batterStats.setBatBalls(batterStats.getBatBalls() + 1);
        }
        batterStats.setBatRuns(batterStats.getBatRuns() + outcome.batRuns());
        if (outcome.batRuns() == 4) {
            batterStats.setFours(batterStats.getFours() + 1);
        } else if (outcome.batRuns() == 6) {
            batterStats.setSixes(batterStats.getSixes() + 1);
        }
        if (outcome.wicket()) {
            batterStats.setDismissal(outcome.dismissalType().name());
        }
        statsRepository.save(batterStats);

        // Ensure incoming striker row exists if wicket fell and innings continues
        if (outcome.wicket() && !outcome.inningsCompleted()) {
            UUID newStriker = outcome.after().strikerId();
            if (statsRepository.findByInningsIdAndPlayerId(inningsId, newStriker).isEmpty()) {
                statsRepository.save(new PlayerInningsStats(UUID.randomUUID(), inningsId, newStriker));
            }
        }

        PlayerInningsStats bowlerStats = statsRepository.findByInningsIdAndPlayerId(inningsId, outcome.bowlerId())
                .orElseGet(() -> new PlayerInningsStats(UUID.randomUUID(), inningsId, outcome.bowlerId()));
        if (outcome.legal()) {
            bowlerStats.setBowlLegalBalls(bowlerStats.getBowlLegalBalls() + 1);
        }
        bowlerStats.setBowlRuns(bowlerStats.getBowlRuns() + outcome.batRuns() + outcome.extras());
        if (outcome.wicket()) {
            bowlerStats.setBowlWickets(bowlerStats.getBowlWickets() + 1);
        }
        statsRepository.save(bowlerStats);
    }

    private void voidRemainingOvers(UUID inningsId, Instant now) {
        List<Over> voided = new ArrayList<>();
        for (Over openOver : overRepository.findByInningsIdAndStatus(inningsId, "OPEN")) {
            openOver.setStatus("VOID");
            openOver.setSettledAt(now);
            overRepository.save(openOver);
            voided.add(openOver);
        }
        for (Over lockedOver : overRepository.findByInningsIdAndStatus(inningsId, "LOCKED")) {
            lockedOver.setStatus("VOID");
            lockedOver.setSettledAt(now);
            overRepository.save(lockedOver);
            voided.add(lockedOver);
        }
        predictionSettlementService.voidOversPredictions(voided, now);
    }

    private void completeCycleAndStartNext(Match match, MatchCycle cycle, Innings innings2, Instant now) {
        Innings innings1 = inningsRepository.findByCycleIdAndInningsNo(cycle.getId(), (short) 1)
                .orElseThrow(() -> new IllegalStateException("Innings 1 missing for cycle " + cycle.getId()));

        if (innings2.getRuns() > innings1.getRuns()) {
            cycle.setWinnerTeamId(innings2.getBattingTeamId());
            cycle.setResultSummary("Chasing team won by " + (10 - innings2.getWickets()) + " wickets");
        } else if (innings2.getRuns() == innings1.getRuns()) {
            cycle.setWinnerTeamId(null);
            cycle.setResultSummary("Match tied at " + innings1.getRuns() + " runs");
        } else {
            cycle.setWinnerTeamId(innings1.getBattingTeamId());
            cycle.setResultSummary("Defending team won by " + (innings1.getRuns() - innings2.getRuns()) + " runs");
        }
        cycle.setStatus("COMPLETED");
        cycle.setEndedAt(now);
        cycleRepository.save(cycle);

        initializeNewCycle(match, cycle.getCycleNumber() + 1, now);
    }

    private List<UUID> selectBowlingRotation(List<Player> bowlingSquad) {
        List<UUID> bowlers = bowlingSquad.stream()
                .filter(p -> "BOWLER".equals(p.getRole()) || "ALL_ROUNDER".equals(p.getRole()))
                .sorted(Comparator.comparingInt(Player::getBattingOrder).reversed())
                .limit(5)
                .map(Player::getId)
                .toList();
        if (!bowlers.isEmpty()) {
            return bowlers;
        }
        return bowlingSquad.stream().map(Player::getId).toList();
    }
}

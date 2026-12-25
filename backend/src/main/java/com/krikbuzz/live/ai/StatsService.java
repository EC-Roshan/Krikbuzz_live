package com.krikbuzz.live.ai;

import com.krikbuzz.live.ai.AiDtos.InningsSummaryFacts;
import com.krikbuzz.live.ai.VerifiedMatchFacts.PlayerFact;
import com.krikbuzz.live.exception.NotFoundException;
import com.krikbuzz.live.match.Ball;
import com.krikbuzz.live.match.BallRepository;
import com.krikbuzz.live.match.Innings;
import com.krikbuzz.live.match.InningsRepository;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchCycle;
import com.krikbuzz.live.match.MatchCycleRepository;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.match.Player;
import com.krikbuzz.live.match.PlayerInningsStats;
import com.krikbuzz.live.match.PlayerInningsStatsRepository;
import com.krikbuzz.live.match.PlayerRepository;
import com.krikbuzz.live.match.Team;
import com.krikbuzz.live.match.TeamRepository;
import com.krikbuzz.live.scoring.ScoreState;
import com.krikbuzz.live.scoring.ScoringEngine;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StatsService {

    private final MatchRepository matchRepository;
    private final MatchCycleRepository cycleRepository;
    private final InningsRepository inningsRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final PlayerInningsStatsRepository statsRepository;
    private final BallRepository ballRepository;

    public StatsService(
            MatchRepository matchRepository,
            MatchCycleRepository cycleRepository,
            InningsRepository inningsRepository,
            TeamRepository teamRepository,
            PlayerRepository playerRepository,
            PlayerInningsStatsRepository statsRepository,
            BallRepository ballRepository
    ) {
        this.matchRepository = matchRepository;
        this.cycleRepository = cycleRepository;
        this.inningsRepository = inningsRepository;
        this.teamRepository = teamRepository;
        this.playerRepository = playerRepository;
        this.statsRepository = statsRepository;
        this.ballRepository = ballRepository;
    }

    @Transactional(readOnly = true)
    public VerifiedMatchFacts loadVerifiedFacts(String matchId, Integer requestedInningsNo) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new NotFoundException("MATCH_NOT_FOUND", "Match not found: " + matchId));

        UUID cycleId = match.getCurrentCycleId();
        if (cycleId == null) {
            throw new NotFoundException("CYCLE_NOT_FOUND", "No active cycle for match: " + matchId);
        }
        MatchCycle cycle = cycleRepository.findById(cycleId)
                .orElseThrow(() -> new NotFoundException("CYCLE_NOT_FOUND", "Cycle not found"));

        Innings innings;
        if (requestedInningsNo != null) {
            innings = inningsRepository.findByCycleIdAndInningsNo(cycleId, requestedInningsNo.shortValue())
                    .orElse(null);
            if (innings == null) {
                innings = inningsRepository.findByCycleIdAndStatus(cycleId, "LIVE").orElse(null);
            }
        } else {
            innings = inningsRepository.findByCycleIdAndStatus(cycleId, "LIVE")
                    .orElseGet(() -> inningsRepository.findByCycleIdOrderByInningsNoAsc(cycleId).stream()
                            .reduce((a, b) -> b).orElse(null));
        }

        if (innings == null) {
            throw new NotFoundException("INNINGS_NOT_FOUND", "No innings found for cycle");
        }

        return buildFacts(match, cycle, innings);
    }

    @Transactional(readOnly = true)
    public InningsSummaryFacts loadInningsSummaryFacts(UUID inningsId) {
        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() -> new NotFoundException("INNINGS_NOT_FOUND", "Innings not found: " + inningsId));
        MatchCycle cycle = cycleRepository.findById(innings.getCycleId())
                .orElseThrow(() -> new NotFoundException("CYCLE_NOT_FOUND", "Cycle not found"));
        Match match = matchRepository.findById(cycle.getMatchId())
                .orElseThrow(() -> new NotFoundException("MATCH_NOT_FOUND", "Match not found"));

        VerifiedMatchFacts f = buildFacts(match, cycle, innings);
        PlayerFact topBat = f.topScorers().isEmpty() ? null : f.topScorers().get(0);
        PlayerFact topBowl = f.topWicketTakers().isEmpty() ? null : f.topWicketTakers().get(0);

        return new InningsSummaryFacts(
                innings.getId(),
                match.getId(),
                cycle.getId(),
                innings.getInningsNo(),
                f.battingTeamName(),
                f.bowlingTeamName(),
                f.runs(),
                f.wickets(),
                f.oversDisplay(),
                f.target(),
                f.totalFours(),
                f.totalSixes(),
                topBat != null ? topBat.name() : null,
                topBat != null ? topBat.batRuns() : 0,
                topBowl != null ? topBowl.name() : null,
                topBowl != null ? topBowl.bowlWickets() : 0,
                topBowl != null ? topBowl.bowlRuns() : 0,
                cycle.getResultSummary()
        );
    }

    private VerifiedMatchFacts buildFacts(Match match, MatchCycle cycle, Innings innings) {
        Map<UUID, Team> teams = teamRepository.findAllById(
                List.of(innings.getBattingTeamId(), innings.getBowlingTeamId())
        ).stream().collect(Collectors.toMap(Team::getId, Function.identity()));

        String battingTeam = teams.get(innings.getBattingTeamId()).getName();
        String bowlingTeam = teams.get(innings.getBowlingTeamId()).getName();

        List<Player> allSquad = new ArrayList<>();
        allSquad.addAll(playerRepository.findByTeamIdOrderByBattingOrderAsc(innings.getBattingTeamId()));
        allSquad.addAll(playerRepository.findByTeamIdOrderByBattingOrderAsc(innings.getBowlingTeamId()));
        Map<UUID, Player> playerMap = allSquad.stream().collect(Collectors.toMap(Player::getId, Function.identity()));

        List<PlayerInningsStats> statsList = statsRepository.findByInningsId(innings.getId());
        List<PlayerFact> playerFacts = new ArrayList<>(statsList.size());
        int totalFours = 0;
        int totalSixes = 0;

        for (PlayerInningsStats st : statsList) {
            Player p = playerMap.get(st.getPlayerId());
            if (p == null) continue;
            totalFours += st.getFours();
            totalSixes += st.getSixes();
            double econ = st.getBowlLegalBalls() == 0
                    ? 0.0
                    : Math.round((st.getBowlRuns() * 6.0 / st.getBowlLegalBalls()) * 100.0) / 100.0;
            playerFacts.add(new PlayerFact(
                    p.getId(),
                    p.getName(),
                    st.getBatRuns(),
                    st.getBatBalls(),
                    st.getFours(),
                    st.getSixes(),
                    st.getBowlLegalBalls(),
                    ScoreState.formatOvers(st.getBowlLegalBalls()),
                    st.getBowlRuns(),
                    st.getBowlWickets(),
                    econ
            ));
        }

        int maxRuns = playerFacts.stream().mapToInt(PlayerFact::batRuns).max().orElse(0);
        List<PlayerFact> topScorers = maxRuns == 0
                ? List.of()
                : playerFacts.stream()
                        .filter(p -> p.batRuns() == maxRuns)
                        .sorted(Comparator.comparing(PlayerFact::name))
                        .toList();

        int maxWickets = playerFacts.stream().mapToInt(PlayerFact::bowlWickets).max().orElse(0);
        List<PlayerFact> topWicketTakers = maxWickets == 0
                ? List.of()
                : playerFacts.stream()
                        .filter(p -> p.bowlWickets() == maxWickets)
                        .sorted(Comparator.comparingInt(PlayerFact::bowlRuns).thenComparing(PlayerFact::name))
                        .toList();

        int totalExtras = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(match.getId(), 0L).stream()
                .filter(b -> b.getInningsId().equals(innings.getId()))
                .mapToInt(Ball::getExtras)
                .sum();

        int remainingBalls = Math.max(0, ScoringEngine.MAX_LEGAL_BALLS - innings.getLegalBalls());
        double rr = ScoreState.calculateRunRate(innings.getRuns(), innings.getLegalBalls());
        Double rrr = ScoreState.calculateRequiredRunRate(innings.getRuns(), innings.getLegalBalls(), innings.getTarget());

        return new VerifiedMatchFacts(
                match.getId(),
                cycle.getId(),
                cycle.getCycleNumber(),
                innings.getInningsNo(),
                innings.getStatus(),
                battingTeam,
                bowlingTeam,
                innings.getRuns(),
                innings.getWickets(),
                innings.getLegalBalls(),
                ScoreState.formatOvers(innings.getLegalBalls()),
                rr,
                rrr,
                innings.getTarget(),
                remainingBalls,
                totalFours,
                totalSixes,
                totalExtras,
                topScorers,
                topWicketTakers,
                playerFacts,
                cycle.getResultSummary(),
                match.getLastSeq()
        );
    }
}

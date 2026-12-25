package com.krikbuzz.live.leaderboard;

import com.krikbuzz.live.exception.NotFoundException;
import com.krikbuzz.live.leaderboard.LeaderboardDtos.LeaderboardEntryDto;
import com.krikbuzz.live.leaderboard.LeaderboardDtos.LeaderboardResponse;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.prediction.PredictionPointsRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeaderboardService {

    private final MatchRepository matchRepository;
    private final PredictionPointsRepository pointsRepository;

    public LeaderboardService(MatchRepository matchRepository, PredictionPointsRepository pointsRepository) {
        this.matchRepository = matchRepository;
        this.pointsRepository = pointsRepository;
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse getLeaderboard(String matchId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new NotFoundException("MATCH_NOT_FOUND", "Match not found: " + matchId));

        UUID cycleId = match.getCurrentCycleId();
        if (cycleId == null) {
            return new LeaderboardResponse(null, List.of());
        }
        return new LeaderboardResponse(cycleId, buildEntriesForCycle(cycleId));
    }

    public List<LeaderboardEntryDto> buildEntriesForCycle(UUID cycleId) {
        List<Object[]> rows = pointsRepository.findLeaderboardRows(cycleId);
        return rankRows(rows);
    }

    public static List<LeaderboardEntryDto> rankRows(List<Object[]> rows) {
        List<LeaderboardEntryDto> entries = new ArrayList<>(rows.size());
        int currentRank = 0;
        long previousPoints = Long.MIN_VALUE;

        for (int i = 0; i < rows.size(); i++) {
            Object[] row = rows.get(i);
            UUID userId = (UUID) row[0];
            String name = (String) row[1];
            long points = ((Number) row[2]).longValue();

            if (i == 0 || points != previousPoints) {
                currentRank = i + 1;
            }
            entries.add(new LeaderboardEntryDto(currentRank, userId, name, points));
            previousPoints = points;
        }
        return entries;
    }
}

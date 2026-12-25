package com.krikbuzz.live.ai;

import java.util.List;
import java.util.UUID;

public record VerifiedMatchFacts(
        String matchId,
        UUID cycleId,
        long cycleNumber,
        int inningsNo,
        String inningsStatus,
        String battingTeamName,
        String bowlingTeamName,
        int runs,
        int wickets,
        int legalBalls,
        String oversDisplay,
        double runRate,
        Double requiredRunRate,
        Integer target,
        int remainingBalls,
        int totalFours,
        int totalSixes,
        int totalExtras,
        List<PlayerFact> topScorers,
        List<PlayerFact> topWicketTakers,
        List<PlayerFact> allPlayers,
        String completedCycleResult,
        long asOfSeq
) {
    public record PlayerFact(
            UUID playerId,
            String name,
            int batRuns,
            int batBalls,
            int fours,
            int sixes,
            int bowlLegalBalls,
            String bowlOvers,
            int bowlRuns,
            int bowlWickets,
            double economy
    ) {
    }
}

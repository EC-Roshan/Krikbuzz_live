package com.krikbuzz.live.match;

public record ScoreAfterSnapshot(
        int runs,
        int wickets,
        int legalBalls,
        String overs,
        double runRate,
        Integer target,
        Double requiredRunRate
) {
}

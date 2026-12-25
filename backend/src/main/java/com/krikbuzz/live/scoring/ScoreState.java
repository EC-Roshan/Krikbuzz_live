package com.krikbuzz.live.scoring;

import java.util.UUID;

public record ScoreState(
        int inningsNo,
        int runs,
        int wickets,
        int legalBalls,
        Integer target,
        int overNumber,
        int overLegalBalls,
        int overRuns,
        UUID strikerId,
        UUID nonStrikerId,
        UUID bowlerId,
        int nextBatterIndex,
        int currentBowlerIndex,
        boolean freeHit,
        boolean inningsCompleted,
        boolean overCompleted
) {
    public static String formatOvers(int legalBalls) {
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    public static double calculateRunRate(int runs, int legalBalls) {
        if (legalBalls <= 0) {
            return 0.0;
        }
        return Math.round((runs * 6.0 / legalBalls) * 100.0) / 100.0;
    }

    public static Double calculateRequiredRunRate(int runs, int legalBalls, Integer target) {
        if (target == null) {
            return null;
        }
        int runsNeeded = target - runs;
        if (runsNeeded <= 0) {
            return 0.0;
        }
        int ballsRemaining = ScoringEngine.MAX_LEGAL_BALLS - legalBalls;
        if (ballsRemaining <= 0) {
            return null;
        }
        return Math.round((runsNeeded * 6.0 / ballsRemaining) * 100.0) / 100.0;
    }

    public String oversDisplay() {
        return formatOvers(legalBalls);
    }

    public double runRate() {
        return calculateRunRate(runs, legalBalls);
    }

    public Double requiredRunRate() {
        return calculateRequiredRunRate(runs, legalBalls, target);
    }
}

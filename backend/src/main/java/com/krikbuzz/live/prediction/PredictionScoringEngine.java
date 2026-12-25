package com.krikbuzz.live.prediction;

import org.springframework.stereotype.Component;

@Component
public class PredictionScoringEngine {

    public int score(PredictionBucket predicted, int actualOverRuns) {
        PredictionBucket actual = PredictionBucket.fromRuns(actualOverRuns);
        int distance = Math.abs(predicted.index() - actual.index());
        return switch (distance) {
            case 0 -> 10;
            case 1 -> 3;
            default -> 0;
        };
    }
}

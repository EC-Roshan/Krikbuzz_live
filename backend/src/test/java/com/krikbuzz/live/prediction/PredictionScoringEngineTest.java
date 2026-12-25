package com.krikbuzz.live.prediction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krikbuzz.live.exception.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PredictionScoringEngineTest {

    private final PredictionScoringEngine engine = new PredictionScoringEngine();

    @ParameterizedTest
    @CsvSource({
            "0-5, 0, 10",
            "0-5, 5, 10",
            "0-5, 6, 3",
            "0-5, 10, 3",
            "0-5, 11, 0",
            "6-10, 5, 3",
            "6-10, 6, 10",
            "6-10, 10, 10",
            "6-10, 11, 3",
            "11+, 5, 0",
            "11+, 6, 3",
            "11+, 10, 3",
            "11+, 11, 10",
            "11+, 24, 10"
    })
    void scoresAllNineBucketCombinationsAndBoundaryRuns(String bucketCode, int overRuns, int expectedPoints) {
        PredictionBucket bucket = PredictionBucket.fromCode(bucketCode);
        assertThat(engine.score(bucket, overRuns)).isEqualTo(expectedPoints);
    }

    @Test
    void rejectsInvalidBuckets() {
        assertThatThrownBy(() -> PredictionBucket.fromCode("0-6"))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> PredictionBucket.fromCode(null))
                .isInstanceOf(ValidationException.class);
    }
}

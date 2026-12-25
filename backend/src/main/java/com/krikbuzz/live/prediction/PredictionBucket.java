package com.krikbuzz.live.prediction;

import com.krikbuzz.live.exception.ValidationException;

public enum PredictionBucket {
    ZERO_TO_FIVE("0-5", 0),
    SIX_TO_TEN("6-10", 1),
    ELEVEN_PLUS("11+", 2);

    private final String code;
    private final int index;

    PredictionBucket(String code, int index) {
        this.code = code;
        this.index = index;
    }

    public String code() {
        return code;
    }

    public int index() {
        return index;
    }

    public static PredictionBucket fromCode(String raw) {
        if (raw == null) {
            throw new ValidationException("INVALID_BUCKET", "Bucket must be one of: 0-5, 6-10, 11+");
        }
        String trimmed = raw.trim();
        for (PredictionBucket bucket : values()) {
            if (bucket.code.equals(trimmed)) {
                return bucket;
            }
        }
        throw new ValidationException("INVALID_BUCKET", "Invalid bucket '" + raw + "'. Allowed: 0-5, 6-10, 11+");
    }

    public static PredictionBucket fromRuns(int totalOverRuns) {
        if (totalOverRuns < 0) {
            throw new IllegalArgumentException("Over runs cannot be negative: " + totalOverRuns);
        }
        if (totalOverRuns <= 5) {
            return ZERO_TO_FIVE;
        }
        if (totalOverRuns <= 10) {
            return SIX_TO_TEN;
        }
        return ELEVEN_PLUS;
    }
}

package com.krikbuzz.live.prediction;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public final class PredictionDtos {

    private PredictionDtos() {
    }

    public record PredictionRequest(
            @NotNull(message = "innings is required")
            @Min(value = 1, message = "innings must be 1 or 2")
            @Max(value = 2, message = "innings must be 1 or 2")
            Integer innings,

            @NotNull(message = "over is required")
            @Min(value = 1, message = "over must be between 1 and 20")
            @Max(value = 20, message = "over must be between 1 and 20")
            Integer over,

            @NotBlank(message = "bucket is required")
            String bucket,

            UUID cycleId
    ) {
    }

    public record PredictionResponse(
            UUID id,
            UUID cycleId,
            int innings,
            int over,
            String bucket,
            String status,
            Short points
    ) {
    }
}

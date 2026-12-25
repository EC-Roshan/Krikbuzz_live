package com.krikbuzz.live.scoring;

import java.util.UUID;

public record DeliveryOutcome(
        ScoreState after,
        boolean legal,
        int batRuns,
        int extras,
        ExtraType extraType,
        boolean wicket,
        DismissalType dismissalType,
        UUID batterId,
        UUID bowlerId,
        int deliveryOverNumber,
        int overRunsAfter,
        int overLegalCountAfter,
        boolean overCompleted,
        boolean inningsCompleted,
        boolean targetReached
) {
}

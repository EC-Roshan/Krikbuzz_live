package com.krikbuzz.live.scoring;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ScoringEngine {

    public static final int MAX_OVERS = 20;
    public static final int MAX_LEGAL_BALLS = 120;
    public static final int MAX_WICKETS = 10;

    public DeliveryOutcome apply(
            ScoreState before,
            DeliveryCommand command,
            List<UUID> battingOrder,
            List<UUID> bowlingRotation
    ) {
        if (before.inningsCompleted()) {
            throw new IllegalStateException("Cannot apply delivery to a completed innings");
        }
        if (before.freeHit() && command.isWicket()) {
            throw new IllegalStateException("Bowled/caught dismissal is not permitted on a free hit");
        }
        if (bowlingRotation == null || bowlingRotation.isEmpty()) {
            throw new IllegalArgumentException("Bowling rotation must not be empty");
        }

        UUID batterId = before.strikerId();
        UUID bowlerId = before.bowlerId();
        boolean legal = command.isLegal();
        int batRuns = command.batRuns();
        int extras = command.extras();
        ExtraType extraType = command.extraType();
        boolean wicket = command.isWicket();
        DismissalType dismissalType = command.dismissalType();

        int newRuns = before.runs() + batRuns + extras;
        int newWickets = before.wickets() + (wicket ? 1 : 0);
        int newLegalBalls = before.legalBalls() + (legal ? 1 : 0);

        int newOverLegal = before.overLegalBalls() + (legal ? 1 : 0);
        int newOverRuns = before.overRuns() + batRuns + extras;

        boolean targetReached = before.target() != null && newRuns >= before.target();
        boolean inningsCompleted = targetReached || newWickets >= MAX_WICKETS || newLegalBalls >= MAX_LEGAL_BALLS;
        boolean overCompleted = newOverLegal == 6;

        UUID nextStriker = before.strikerId();
        UUID nextNonStriker = before.nonStrikerId();
        int nextBatterIndex = before.nextBatterIndex();

        if (wicket) {
            if (!inningsCompleted && nextBatterIndex < battingOrder.size()) {
                nextStriker = battingOrder.get(nextBatterIndex);
                nextBatterIndex++;
            }
        } else if (batRuns % 2 == 1) {
            UUID temp = nextStriker;
            nextStriker = nextNonStriker;
            nextNonStriker = temp;
        }

        int nextOverNumber = before.overNumber();
        int nextOverLegal = newOverLegal;
        int nextOverRuns = newOverRuns;
        UUID nextBowler = bowlerId;
        int nextBowlerIndex = before.currentBowlerIndex();

        if (overCompleted && !inningsCompleted) {
            UUID temp = nextStriker;
            nextStriker = nextNonStriker;
            nextNonStriker = temp;

            nextBowlerIndex = (before.currentBowlerIndex() + 1) % bowlingRotation.size();
            nextBowler = bowlingRotation.get(nextBowlerIndex);
            nextOverNumber = before.overNumber() + 1;
            nextOverLegal = 0;
            nextOverRuns = 0;
        }

        boolean nextFreeHit;
        if (extraType == ExtraType.NO_BALL) {
            nextFreeHit = true;
        } else if (legal) {
            nextFreeHit = false;
        } else {
            nextFreeHit = before.freeHit();
        }

        ScoreState after = new ScoreState(
                before.inningsNo(),
                newRuns,
                newWickets,
                newLegalBalls,
                before.target(),
                nextOverNumber,
                nextOverLegal,
                nextOverRuns,
                nextStriker,
                nextNonStriker,
                nextBowler,
                nextBatterIndex,
                nextBowlerIndex,
                nextFreeHit,
                inningsCompleted,
                overCompleted
        );

        return new DeliveryOutcome(
                after,
                legal,
                batRuns,
                extras,
                extraType,
                wicket,
                dismissalType,
                batterId,
                bowlerId,
                before.overNumber(),
                newOverRuns,
                newOverLegal,
                overCompleted,
                inningsCompleted,
                targetReached
        );
    }
}

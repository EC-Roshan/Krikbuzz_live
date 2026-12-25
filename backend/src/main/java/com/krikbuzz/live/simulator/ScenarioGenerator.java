package com.krikbuzz.live.simulator;

import com.krikbuzz.live.scoring.DeliveryCommand;
import com.krikbuzz.live.scoring.DismissalType;
import com.krikbuzz.live.scoring.ScoreState;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

@Component
public class ScenarioGenerator {

    public DeliveryCommand nextDelivery(ScoreState state) {
        return nextDelivery(state, ThreadLocalRandom.current());
    }

    public DeliveryCommand nextDelivery(ScoreState state, Random random) {
        int roll = random.nextInt(100);
        if (state.freeHit()) {
            // Never generate a bowled/caught dismissal on a free hit
            if (roll < 25) return DeliveryCommand.dot();
            if (roll < 55) return DeliveryCommand.runs(1);
            if (roll < 70) return DeliveryCommand.runs(2);
            if (roll < 75) return DeliveryCommand.runs(3);
            if (roll < 88) return DeliveryCommand.runs(4);
            if (roll < 96) return DeliveryCommand.runs(6);
            return DeliveryCommand.wide();
        }

        if (roll < 28) return DeliveryCommand.dot();
        if (roll < 62) return DeliveryCommand.runs(1);
        if (roll < 73) return DeliveryCommand.runs(2);
        if (roll < 76) return DeliveryCommand.runs(3);
        if (roll < 86) return DeliveryCommand.runs(4);
        if (roll < 91) return DeliveryCommand.runs(6);
        if (roll < 94) return DeliveryCommand.wide();
        if (roll < 96) return DeliveryCommand.noBall(random.nextInt(10) < 3 ? 1 : 0);
        return DeliveryCommand.wicket(random.nextBoolean() ? DismissalType.BOWLED : DismissalType.CAUGHT);
    }
}

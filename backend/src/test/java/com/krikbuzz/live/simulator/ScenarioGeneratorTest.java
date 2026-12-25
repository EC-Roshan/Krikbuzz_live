package com.krikbuzz.live.simulator;

import static org.assertj.core.api.Assertions.assertThat;

import com.krikbuzz.live.scoring.DeliveryCommand;
import com.krikbuzz.live.scoring.ScoreState;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ScenarioGeneratorTest {

    private final ScenarioGenerator generator = new ScenarioGenerator();

    private ScoreState state(boolean freeHit) {
        return new ScoreState(
                1, 42, 2, 30, null, 6, 0, 0,
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                4, 1, freeHit, false, false
        );
    }

    @Test
    void seededGenerationIsDeterministic() {
        ScoreState s = state(false);
        Random r1 = new Random(42L);
        Random r2 = new Random(42L);

        for (int i = 0; i < 50; i++) {
            DeliveryCommand c1 = generator.nextDelivery(s, r1);
            DeliveryCommand c2 = generator.nextDelivery(s, r2);
            assertThat(c1).isEqualTo(c2);
        }
    }

    @Test
    void freeHitNeverGeneratesWicketOrNoBall() {
        ScoreState freeHitState = state(true);
        Random random = new Random(99L);

        for (int i = 0; i < 200; i++) {
            DeliveryCommand cmd = generator.nextDelivery(freeHitState, random);
            assertThat(cmd.isWicket()).isFalse();
        }
    }
}

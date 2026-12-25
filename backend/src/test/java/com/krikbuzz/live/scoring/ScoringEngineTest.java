package com.krikbuzz.live.scoring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ScoringEngineTest {

    private final ScoringEngine engine = new ScoringEngine();
    private final List<UUID> batters = IntStream.range(0, 11).mapToObj(i -> UUID.randomUUID()).toList();
    private final List<UUID> bowlers = IntStream.range(0, 5).mapToObj(i -> UUID.randomUUID()).toList();

    private ScoreState initialState(Integer target) {
        return new ScoreState(
                target == null ? 1 : 2,
                0,
                0,
                0,
                target,
                1,
                0,
                0,
                batters.get(0),
                batters.get(1),
                bowlers.get(0),
                2,
                0,
                false,
                false,
                false
        );
    }

    @Test
    void formatsOversAndRunRateCorrectly() {
        assertThat(ScoreState.formatOvers(0)).isEqualTo("0.0");
        assertThat(ScoreState.calculateRunRate(0, 0)).isEqualTo(0.0);
        assertThat(ScoreState.formatOvers(53)).isEqualTo("8.5");
        assertThat(ScoreState.calculateRunRate(76, 53)).isEqualTo(8.60);

        assertThat(ScoreState.calculateRequiredRunRate(50, 30, null)).isNull();
        assertThat(ScoreState.calculateRequiredRunRate(60, 60, 120)).isEqualTo(6.0);
        assertThat(ScoreState.calculateRequiredRunRate(125, 110, 120)).isEqualTo(0.0);
        assertThat(ScoreState.calculateRequiredRunRate(100, 120, 120)).isNull();
    }

    @Test
    void appliesAllDeliveryTypesStrikeRotationAndExtras() {
        ScoreState state = initialState(null);

        // Dot ball
        state = engine.apply(state, DeliveryCommand.dot(), batters, bowlers).after();
        assertThat(state.runs()).isZero();
        assertThat(state.legalBalls()).isEqualTo(1);
        assertThat(state.strikerId()).isEqualTo(batters.get(0));

        // Single swaps strike
        state = engine.apply(state, DeliveryCommand.runs(1), batters, bowlers).after();
        assertThat(state.runs()).isEqualTo(1);
        assertThat(state.legalBalls()).isEqualTo(2);
        assertThat(state.strikerId()).isEqualTo(batters.get(1));

        // Wide adds 1 run, does NOT increment legalBalls
        state = engine.apply(state, DeliveryCommand.wide(), batters, bowlers).after();
        assertThat(state.runs()).isEqualTo(2);
        assertThat(state.legalBalls()).isEqualTo(2);

        // Double & Triple
        state = engine.apply(state, DeliveryCommand.runs(2), batters, bowlers).after();
        assertThat(state.strikerId()).isEqualTo(batters.get(1));
        state = engine.apply(state, DeliveryCommand.runs(3), batters, bowlers).after();
        assertThat(state.strikerId()).isEqualTo(batters.get(0));

        // No-ball with 4 runs: 5 total, no legal ball, sets freeHit
        state = engine.apply(state, DeliveryCommand.noBall(4), batters, bowlers).after();
        assertThat(state.runs()).isEqualTo(12);
        assertThat(state.legalBalls()).isEqualTo(4);
        assertThat(state.freeHit()).isTrue();

        // Wicket on free hit is rejected
        ScoreState freeHitState = state;
        assertThatThrownBy(() -> engine.apply(freeHitState, DeliveryCommand.wicket(DismissalType.BOWLED), batters, bowlers))
                .isInstanceOf(IllegalStateException.class);

        // Six clears free hit
        state = engine.apply(state, DeliveryCommand.runs(6), batters, bowlers).after();
        assertThat(state.runs()).isEqualTo(18);
        assertThat(state.legalBalls()).isEqualTo(5);
        assertThat(state.freeHit()).isFalse();

        // 6th legal ball completes over, swaps strike, rotates bowler
        var outcome = engine.apply(state, DeliveryCommand.runs(4), batters, bowlers);
        assertThat(outcome.overCompleted()).isTrue();
        assertThat(outcome.after().legalBalls()).isEqualTo(6);
        assertThat(outcome.after().oversDisplay()).isEqualTo("1.0");
        assertThat(outcome.after().overNumber()).isEqualTo(2);
        assertThat(outcome.after().bowlerId()).isEqualTo(bowlers.get(1));
        assertThat(outcome.after().strikerId()).isEqualTo(batters.get(1));
    }

    @Test
    void wicketReplacesStrikerAndEndsInningsAtTenWickets() {
        ScoreState state = initialState(null);
        for (int i = 0; i < 9; i++) {
            state = engine.apply(state, DeliveryCommand.wicket(DismissalType.CAUGHT), batters, bowlers).after();
            assertThat(state.inningsCompleted()).isFalse();
        }
        var tenth = engine.apply(state, DeliveryCommand.wicket(DismissalType.BOWLED), batters, bowlers);
        assertThat(tenth.inningsCompleted()).isTrue();
        assertThat(tenth.after().wickets()).isEqualTo(10);
    }

    @Test
    void endsInningsWhenTargetReachedOrMaxBalls() {
        ScoreState chase = initialState(5);
        var reached = engine.apply(chase, DeliveryCommand.runs(6), batters, bowlers);
        assertThat(reached.targetReached()).isTrue();
        assertThat(reached.inningsCompleted()).isTrue();

        ScoreState slog = initialState(null);
        for (int i = 0; i < 120; i++) {
            slog = engine.apply(slog, DeliveryCommand.dot(), batters, bowlers).after();
        }
        assertThat(slog.legalBalls()).isEqualTo(120);
        assertThat(slog.inningsCompleted()).isTrue();
    }
}

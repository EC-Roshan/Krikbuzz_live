CREATE TABLE predictions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id),
    cycle_id UUID NOT NULL REFERENCES match_cycles(id),
    innings_id UUID NOT NULL REFERENCES innings(id),
    over_id UUID NOT NULL REFERENCES overs(id),
    bucket VARCHAR(5) NOT NULL,
    status VARCHAR(16) NOT NULL,
    points SMALLINT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    settled_at TIMESTAMPTZ NULL,
    CONSTRAINT uq_predictions_user_over UNIQUE (user_id, over_id),
    CONSTRAINT chk_predictions_bucket CHECK (bucket IN ('0-5', '6-10', '11+')),
    CONSTRAINT chk_predictions_status CHECK (status IN ('PENDING', 'RESOLVED', 'VOID')),
    CONSTRAINT chk_predictions_points CHECK (points IS NULL OR points IN (0, 3, 10))
);

CREATE TABLE prediction_points (
    id UUID PRIMARY KEY,
    prediction_id UUID NOT NULL REFERENCES predictions(id),
    user_id UUID NOT NULL REFERENCES users(id),
    cycle_id UUID NOT NULL REFERENCES match_cycles(id),
    points SMALLINT NOT NULL,
    awarded_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_prediction_points_prediction UNIQUE (prediction_id),
    CONSTRAINT chk_prediction_points_val CHECK (points IN (0, 3, 10))
);

CREATE INDEX idx_predictions_over_status ON predictions(over_id, status);
CREATE INDEX idx_prediction_points_cycle_user ON prediction_points(cycle_id, user_id);

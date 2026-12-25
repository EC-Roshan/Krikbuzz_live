CREATE TABLE outbox_events (
    id UUID PRIMARY KEY,
    match_id TEXT NOT NULL REFERENCES matches(id),
    seq BIGINT NULL,
    event_type VARCHAR(32) NOT NULL,
    event_id UUID NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    attempts INT NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    published_at TIMESTAMPTZ NULL,
    CONSTRAINT uq_outbox_event_id UNIQUE (event_id),
    CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING', 'PUBLISHED', 'FAILED'))
);

CREATE TABLE ai_jobs (
    id UUID PRIMARY KEY,
    type VARCHAR(32) NOT NULL,
    reference_id UUID NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'READY',
    attempts INT NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    lease_until TIMESTAMPTZ NULL,
    input_hash CHAR(64) NULL,
    last_error_code VARCHAR(64) NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_ai_jobs_type_ref UNIQUE (type, reference_id),
    CONSTRAINT chk_ai_jobs_status CHECK (status IN ('READY', 'LEASED', 'COMPLETED', 'FAILED', 'DEAD_LETTER'))
);

CREATE INDEX idx_outbox_due ON outbox_events(status, next_attempt_at);
CREATE INDEX idx_job_due ON ai_jobs(status, next_attempt_at);

ALTER TABLE ai_jobs
    ADD COLUMN claim_token UUID NULL;

CREATE TABLE commentary (
    ball_id UUID PRIMARY KEY REFERENCES balls(id),
    match_id TEXT NOT NULL REFERENCES matches(id),
    cycle_id UUID NOT NULL REFERENCES match_cycles(id),
    ball_seq BIGINT NOT NULL,
    commentary_text VARCHAR(280) NOT NULL,
    source VARCHAR(16) NOT NULL,
    provider VARCHAR(32) NOT NULL,
    model VARCHAR(80) NOT NULL,
    input_hash CHAR(64) NOT NULL,
    generated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    status VARCHAR(16) NOT NULL,
    CONSTRAINT uq_commentary_match_seq UNIQUE (match_id, ball_seq),
    CONSTRAINT chk_commentary_source CHECK (source IN ('AI', 'CACHE', 'FALLBACK')),
    CONSTRAINT chk_commentary_status CHECK (status IN ('COMPLETED', 'FALLBACK'))
);

CREATE TABLE innings_summary (
    innings_id UUID PRIMARY KEY REFERENCES innings(id),
    match_id TEXT NOT NULL REFERENCES matches(id),
    cycle_id UUID NOT NULL REFERENCES match_cycles(id),
    highlights JSONB NOT NULL,
    source VARCHAR(16) NOT NULL,
    model VARCHAR(80) NOT NULL,
    generated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_innings_summary_source CHECK (source IN ('AI', 'FALLBACK'))
);

CREATE TABLE ai_cache (
    input_hash CHAR(64) PRIMARY KEY,
    model VARCHAR(80) NOT NULL,
    prompt_version VARCHAR(16) NOT NULL,
    text VARCHAR(280) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_commentary_match_seq ON commentary(match_id, ball_seq);

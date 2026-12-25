CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL,
    name VARCHAR(80) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(8) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('FAN', 'ADMIN'))
);

CREATE TABLE matches (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    status VARCHAR(16) NOT NULL,
    current_cycle_id UUID NULL,
    last_seq BIGINT NOT NULL DEFAULT 0,
    next_due_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_matches_status CHECK (status IN ('SCHEDULED', 'LIVE', 'PAUSED', 'COMPLETED')),
    CONSTRAINT chk_matches_last_seq CHECK (last_seq >= 0)
);

INSERT INTO matches (id, title, status, last_seq)
VALUES ('demo', 'Krikbuzz Live Demo T20', 'LIVE', 0)
ON CONFLICT (id) DO NOTHING;

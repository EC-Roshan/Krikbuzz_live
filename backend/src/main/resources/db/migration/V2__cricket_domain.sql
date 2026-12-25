CREATE TABLE teams (
    id UUID PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    short_name VARCHAR(8) NOT NULL,
    color VARCHAR(7) NOT NULL,
    CONSTRAINT uq_teams_name UNIQUE (name)
);

CREATE TABLE players (
    id UUID PRIMARY KEY,
    team_id UUID NOT NULL REFERENCES teams(id),
    name VARCHAR(80) NOT NULL,
    role VARCHAR(24) NOT NULL,
    batting_order SMALLINT NOT NULL,
    CONSTRAINT uq_players_team_order UNIQUE (team_id, batting_order),
    CONSTRAINT chk_players_role CHECK (role IN ('BATTER', 'ALL_ROUNDER', 'WICKET_KEEPER', 'BOWLER')),
    CONSTRAINT chk_players_order CHECK (batting_order BETWEEN 1 AND 11)
);

CREATE TABLE match_cycles (
    id UUID PRIMARY KEY,
    match_id TEXT NOT NULL REFERENCES matches(id),
    cycle_number BIGINT NOT NULL,
    home_team_id UUID NOT NULL REFERENCES teams(id),
    away_team_id UUID NOT NULL REFERENCES teams(id),
    status VARCHAR(16) NOT NULL,
    winner_team_id UUID NULL REFERENCES teams(id),
    result_summary TEXT NULL,
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    ended_at TIMESTAMPTZ NULL,
    CONSTRAINT uq_match_cycles_number UNIQUE (match_id, cycle_number),
    CONSTRAINT chk_match_cycles_teams_differ CHECK (home_team_id <> away_team_id),
    CONSTRAINT chk_match_cycles_status CHECK (status IN ('LIVE', 'COMPLETED'))
);

ALTER TABLE matches
    ADD CONSTRAINT fk_matches_current_cycle
    FOREIGN KEY (current_cycle_id) REFERENCES match_cycles(id);

CREATE TABLE innings (
    id UUID PRIMARY KEY,
    cycle_id UUID NOT NULL REFERENCES match_cycles(id),
    innings_no SMALLINT NOT NULL,
    batting_team_id UUID NOT NULL REFERENCES teams(id),
    bowling_team_id UUID NOT NULL REFERENCES teams(id),
    runs INT NOT NULL DEFAULT 0,
    wickets SMALLINT NOT NULL DEFAULT 0,
    legal_balls INT NOT NULL DEFAULT 0,
    target INT NULL,
    striker_id UUID NOT NULL REFERENCES players(id),
    non_striker_id UUID NOT NULL REFERENCES players(id),
    bowler_id UUID NOT NULL REFERENCES players(id),
    free_hit BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(16) NOT NULL,
    CONSTRAINT uq_innings_cycle_no UNIQUE (cycle_id, innings_no),
    CONSTRAINT chk_innings_no CHECK (innings_no IN (1, 2)),
    CONSTRAINT chk_innings_runs CHECK (runs >= 0),
    CONSTRAINT chk_innings_wickets CHECK (wickets BETWEEN 0 AND 10),
    CONSTRAINT chk_innings_legal_balls CHECK (legal_balls BETWEEN 0 AND 120),
    CONSTRAINT chk_innings_target CHECK (target IS NULL OR target > 0),
    CONSTRAINT chk_innings_status CHECK (status IN ('LIVE', 'COMPLETED'))
);

CREATE TABLE overs (
    id UUID PRIMARY KEY,
    innings_id UUID NOT NULL REFERENCES innings(id),
    over_number SMALLINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    legal_count SMALLINT NOT NULL DEFAULT 0,
    runs INT NOT NULL DEFAULT 0,
    locked_at TIMESTAMPTZ NULL,
    settled_at TIMESTAMPTZ NULL,
    CONSTRAINT uq_overs_innings_number UNIQUE (innings_id, over_number),
    CONSTRAINT chk_overs_number CHECK (over_number BETWEEN 1 AND 20),
    CONSTRAINT chk_overs_status CHECK (status IN ('OPEN', 'LOCKED', 'RESOLVED', 'VOID')),
    CONSTRAINT chk_overs_legal_count CHECK (legal_count BETWEEN 0 AND 6),
    CONSTRAINT chk_overs_runs CHECK (runs >= 0)
);

CREATE TABLE balls (
    id UUID PRIMARY KEY,
    match_id TEXT NOT NULL REFERENCES matches(id),
    cycle_id UUID NOT NULL REFERENCES match_cycles(id),
    innings_id UUID NOT NULL REFERENCES innings(id),
    over_id UUID NOT NULL REFERENCES overs(id),
    seq BIGINT NOT NULL,
    delivery_no SMALLINT NOT NULL,
    legal BOOLEAN NOT NULL,
    legal_balls_after INT NOT NULL,
    batter_id UUID NOT NULL REFERENCES players(id),
    bowler_id UUID NOT NULL REFERENCES players(id),
    bat_runs SMALLINT NOT NULL DEFAULT 0,
    extras SMALLINT NOT NULL DEFAULT 0,
    extra_type VARCHAR(16) NOT NULL,
    wicket BOOLEAN NOT NULL DEFAULT FALSE,
    dismissal_type VARCHAR(16) NULL,
    score_after JSONB NOT NULL,
    committed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_balls_match_seq UNIQUE (match_id, seq),
    CONSTRAINT uq_balls_over_delivery UNIQUE (over_id, delivery_no),
    CONSTRAINT chk_balls_seq CHECK (seq > 0),
    CONSTRAINT chk_balls_delivery_no CHECK (delivery_no > 0),
    CONSTRAINT chk_balls_legal_balls_after CHECK (legal_balls_after BETWEEN 0 AND 120),
    CONSTRAINT chk_balls_bat_runs CHECK (bat_runs >= 0),
    CONSTRAINT chk_balls_extras CHECK (extras >= 0),
    CONSTRAINT chk_balls_extra_type CHECK (extra_type IN ('NONE', 'WIDE', 'NO_BALL')),
    CONSTRAINT chk_balls_dismissal_type CHECK (dismissal_type IS NULL OR dismissal_type IN ('BOWLED', 'CAUGHT'))
);

CREATE TABLE player_innings_stats (
    id UUID PRIMARY KEY,
    innings_id UUID NOT NULL REFERENCES innings(id),
    player_id UUID NOT NULL REFERENCES players(id),
    bat_runs INT NOT NULL DEFAULT 0,
    bat_balls INT NOT NULL DEFAULT 0,
    fours INT NOT NULL DEFAULT 0,
    sixes INT NOT NULL DEFAULT 0,
    bowl_legal_balls INT NOT NULL DEFAULT 0,
    bowl_runs INT NOT NULL DEFAULT 0,
    bowl_wickets INT NOT NULL DEFAULT 0,
    dismissal VARCHAR(32) NULL,
    CONSTRAINT uq_player_innings_stats UNIQUE (innings_id, player_id),
    CONSTRAINT chk_pis_nonneg CHECK (
        bat_runs >= 0 AND bat_balls >= 0 AND fours >= 0 AND sixes >= 0
        AND bowl_legal_balls >= 0 AND bowl_runs >= 0 AND bowl_wickets >= 0
    )
);

CREATE TABLE simulator_lease (
    match_id TEXT PRIMARY KEY REFERENCES matches(id),
    holder VARCHAR(128) NOT NULL,
    fencing_token BIGINT NOT NULL DEFAULT 0,
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_balls_match_seq ON balls(match_id, seq);
CREATE INDEX idx_overs_innings_status ON overs(innings_id, status);

-- Seed two original fictional cricket teams and 11 players each (idempotent)
INSERT INTO teams (id, name, short_name, color) VALUES
    ('11111111-1111-1111-1111-111111111101', 'Indigo Strikers', 'IND', '#2563EB'),
    ('22222222-2222-2222-2222-222222222202', 'Crimson Falcons', 'CRF', '#DC2626')
ON CONFLICT (id) DO NOTHING;

INSERT INTO players (id, team_id, name, role, batting_order) VALUES
    ('11111111-1111-1111-1111-000000000101', '11111111-1111-1111-1111-111111111101', 'Aarav Nair', 'BATTER', 1),
    ('11111111-1111-1111-1111-000000000102', '11111111-1111-1111-1111-111111111101', 'Rohan Deshmukh', 'BATTER', 2),
    ('11111111-1111-1111-1111-000000000103', '11111111-1111-1111-1111-111111111101', 'Kabir Malhotra', 'BATTER', 3),
    ('11111111-1111-1111-1111-000000000104', '11111111-1111-1111-1111-111111111101', 'Vivaan Joshi', 'WICKET_KEEPER', 4),
    ('11111111-1111-1111-1111-000000000105', '11111111-1111-1111-1111-111111111101', 'Devansh Kulkarni', 'ALL_ROUNDER', 5),
    ('11111111-1111-1111-1111-000000000106', '11111111-1111-1111-1111-111111111101', 'Siddharth Rao', 'ALL_ROUNDER', 6),
    ('11111111-1111-1111-1111-000000000107', '11111111-1111-1111-1111-111111111101', 'Arjun Verma', 'ALL_ROUNDER', 7),
    ('11111111-1111-1111-1111-000000000108', '11111111-1111-1111-1111-111111111101', 'Pranav Iyer', 'BOWLER', 8),
    ('11111111-1111-1111-1111-000000000109', '11111111-1111-1111-1111-111111111101', 'Ishaan Bhat', 'BOWLER', 9),
    ('11111111-1111-1111-1111-000000000110', '11111111-1111-1111-1111-111111111101', 'Nikhil Menon', 'BOWLER', 10),
    ('11111111-1111-1111-1111-000000000111', '11111111-1111-1111-1111-111111111101', 'Tarun Gill', 'BOWLER', 11),

    ('22222222-2222-2222-2222-000000000201', '22222222-2222-2222-2222-222222222202', 'Zayn Qureshi', 'BATTER', 1),
    ('22222222-2222-2222-2222-000000000202', '22222222-2222-2222-2222-222222222202', 'Aditya Chauhan', 'BATTER', 2),
    ('22222222-2222-2222-2222-000000000203', '22222222-2222-2222-2222-222222222202', 'Kunal Chatterjee', 'WICKET_KEEPER', 3),
    ('22222222-2222-2222-2222-000000000204', '22222222-2222-2222-2222-222222222202', 'Harshvardhan Roy', 'BATTER', 4),
    ('22222222-2222-2222-2222-000000000205', '22222222-2222-2222-2222-222222222202', 'Manav Saxena', 'ALL_ROUNDER', 5),
    ('22222222-2222-2222-2222-000000000206', '22222222-2222-2222-2222-222222222202', 'Raghav Kapoor', 'ALL_ROUNDER', 6),
    ('22222222-2222-2222-2222-000000000207', '22222222-2222-2222-2222-222222222202', 'Yashwant Patil', 'ALL_ROUNDER', 7),
    ('22222222-2222-2222-2222-000000000208', '22222222-2222-2222-2222-222222222202', 'Deepak Saini', 'BOWLER', 8),
    ('22222222-2222-2222-2222-000000000209', '22222222-2222-2222-2222-222222222202', 'Varun Shetty', 'BOWLER', 9),
    ('22222222-2222-2222-2222-000000000210', '22222222-2222-2222-2222-222222222202', 'Samarth Dubey', 'BOWLER', 10),
    ('22222222-2222-2222-2222-000000000211', '22222222-2222-2222-2222-222222222202', 'Omkar Kulkarni', 'BOWLER', 11)
ON CONFLICT (id) DO NOTHING;

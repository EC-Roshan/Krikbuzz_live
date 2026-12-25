-- Isolated PostgreSQL 16 storage benchmark for Krikbuzz Live (10k, 100k, 500k, 1.1M balls)
-- Generates representative match_cycles, innings, overs, balls, commentary, ai_jobs, and outbox_events.

CREATE OR REPLACE FUNCTION bench_insert_balls(start_seq BIGINT, end_seq BIGINT) RETURNS void AS $$
DECLARE
    v_team1 UUID;
    v_team2 UUID;
    v_batter1 UUID;
    v_batter2 UUID;
    v_bowler UUID;
BEGIN
    SELECT id INTO v_team1 FROM teams ORDER BY name LIMIT 1;
    SELECT id INTO v_team2 FROM teams ORDER BY name OFFSET 1 LIMIT 1;
    SELECT id INTO v_batter1 FROM players WHERE team_id = v_team1 ORDER BY batting_order LIMIT 1;
    SELECT id INTO v_batter2 FROM players WHERE team_id = v_team1 ORDER BY batting_order OFFSET 1 LIMIT 1;
    SELECT id INTO v_bowler FROM players WHERE team_id = v_team2 ORDER BY batting_order DESC LIMIT 1;

    CREATE TEMP TABLE IF NOT EXISTS tmp_cycles (cycle_idx BIGINT PRIMARY KEY, id UUID NOT NULL) ON COMMIT PRESERVE ROWS;
    CREATE TEMP TABLE IF NOT EXISTS tmp_innings (inn_idx BIGINT PRIMARY KEY, id UUID NOT NULL, cycle_id UUID NOT NULL) ON COMMIT PRESERVE ROWS;
    CREATE TEMP TABLE IF NOT EXISTS tmp_overs (over_idx BIGINT PRIMARY KEY, id UUID NOT NULL, innings_id UUID NOT NULL, cycle_id UUID NOT NULL) ON COMMIT PRESERVE ROWS;

    -- 1 cycle per 240 balls
    INSERT INTO tmp_cycles (cycle_idx, id)
    SELECT c, gen_random_uuid()
    FROM generate_series(((start_seq - 1) / 240), ((end_seq - 1) / 240)) AS c
    ON CONFLICT (cycle_idx) DO NOTHING;

    INSERT INTO match_cycles (id, match_id, cycle_number, home_team_id, away_team_id, status)
    SELECT tc.id, 'demo', tc.cycle_idx + 1, v_team1, v_team2, 'COMPLETED'
    FROM tmp_cycles tc
    WHERE tc.cycle_idx BETWEEN ((start_seq - 1) / 240) AND ((end_seq - 1) / 240)
    ON CONFLICT (match_id, cycle_number) DO NOTHING;

    -- 1 innings per 120 balls
    INSERT INTO tmp_innings (inn_idx, id, cycle_id)
    SELECT i, gen_random_uuid(), tc.id
    FROM generate_series(((start_seq - 1) / 120), ((end_seq - 1) / 120)) AS i
    JOIN tmp_cycles tc ON tc.cycle_idx = (i / 2)
    ON CONFLICT (inn_idx) DO NOTHING;

    INSERT INTO innings (id, cycle_id, innings_no, batting_team_id, bowling_team_id, runs, wickets, legal_balls, striker_id, non_striker_id, bowler_id, status)
    SELECT ti.id, ti.cycle_id, ((ti.inn_idx % 2) + 1)::smallint, v_team1, v_team2, 165, 5, 120, v_batter1, v_batter2, v_bowler, 'COMPLETED'
    FROM tmp_innings ti
    WHERE ti.inn_idx BETWEEN ((start_seq - 1) / 120) AND ((end_seq - 1) / 120)
    ON CONFLICT (cycle_id, innings_no) DO NOTHING;

    -- 1 over per 6 balls
    INSERT INTO tmp_overs (over_idx, id, innings_id, cycle_id)
    SELECT o, gen_random_uuid(), ti.id, ti.cycle_id
    FROM generate_series(((start_seq - 1) / 6), ((end_seq - 1) / 6)) AS o
    JOIN tmp_innings ti ON ti.inn_idx = (o / 20)
    ON CONFLICT (over_idx) DO NOTHING;

    INSERT INTO overs (id, innings_id, over_number, status, legal_count, runs)
    SELECT tov.id, tov.innings_id, ((tov.over_idx % 20) + 1)::smallint, 'RESOLVED', 6, 8
    FROM tmp_overs tov
    WHERE tov.over_idx BETWEEN ((start_seq - 1) / 6) AND ((end_seq - 1) / 6)
    ON CONFLICT (innings_id, over_number) DO NOTHING;

    INSERT INTO balls (
        id, match_id, cycle_id, innings_id, over_id, seq, delivery_no, legal,
        legal_balls_after, batter_id, bowler_id, bat_runs, extras, extra_type,
        wicket, dismissal_type, score_after, committed_at
    )
    SELECT
        gen_random_uuid(),
        'demo',
        tov.cycle_id,
        tov.innings_id,
        tov.id,
        s,
        (((s - 1) % 6) + 1)::smallint,
        true,
        (((s - 1) % 120) + 1)::int,
        v_batter1,
        v_bowler,
        (s % 7)::smallint,
        0::smallint,
        'NONE',
        (s % 25 = 0),
        CASE WHEN s % 25 = 0 THEN 'CAUGHT' ELSE NULL END,
        jsonb_build_object(
            'runs', (s % 200),
            'wickets', (s % 10),
            'legalBalls', (((s - 1) % 120) + 1),
            'overs', '10.2',
            'runRate', 8.45,
            'target', 175
        ),
        now() - ((1100000 - s) * interval '3 seconds')
    FROM generate_series(start_seq, end_seq) AS s
    JOIN tmp_overs tov ON tov.over_idx = ((s - 1) / 6);

    INSERT INTO commentary (
        ball_id, match_id, cycle_id, ball_seq, commentary_text, source, provider, model, input_hash, status
    )
    SELECT
        b.id,
        'demo',
        b.cycle_id,
        b.seq,
        'Aarav Nair drives Arjun Verma through the gap for a boundary, moving the score along.',
        'AI',
        'groq',
        'openai/gpt-oss-20b',
        md5(b.seq::text) || md5((b.seq + 1)::text),
        'COMPLETED'
    FROM balls b
    WHERE b.seq BETWEEN start_seq AND end_seq;

    INSERT INTO ai_jobs (
        id, type, reference_id, status, attempts, input_hash
    )
    SELECT
        gen_random_uuid(),
        'BALL_COMMENTARY',
        b.id,
        'COMPLETED',
        1,
        md5(b.seq::text) || md5((b.seq + 1)::text)
    FROM balls b
    WHERE b.seq BETWEEN start_seq AND end_seq;

    INSERT INTO outbox_events (
        id, match_id, seq, event_type, event_id, payload, status, attempts, published_at
    )
    SELECT
        gen_random_uuid(),
        'demo',
        b.seq,
        'BALL',
        gen_random_uuid(),
        jsonb_build_object('type', 'ball', 'matchId', 'demo', 'seq', b.seq, 'batRuns', b.bat_runs, 'score', b.score_after),
        'PUBLISHED',
        1,
        b.committed_at
    FROM balls b
    WHERE b.seq BETWEEN start_seq AND end_seq;

    INSERT INTO outbox_events (
        id, match_id, seq, event_type, event_id, payload, status, attempts, published_at
    )
    SELECT
        gen_random_uuid(),
        'demo',
        b.seq,
        'COMMENTARY',
        gen_random_uuid(),
        jsonb_build_object('type', 'commentary', 'matchId', 'demo', 'ballSeq', b.seq, 'text', 'Aarav Nair drives Arjun Verma for 4.'),
        'PUBLISHED',
        1,
        b.committed_at
    FROM balls b
    WHERE b.seq BETWEEN start_seq AND end_seq;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION bench_report(label TEXT) RETURNS TABLE(
    milestone TEXT,
    table_name TEXT,
    data_size TEXT,
    index_size TEXT,
    total_size TEXT,
    db_size TEXT
) AS $$
BEGIN
    RETURN QUERY
    SELECT
        label,
        t.relname::text,
        pg_size_pretty(pg_relation_size(t.relid)),
        pg_size_pretty(pg_indexes_size(t.relid)),
        pg_size_pretty(pg_total_relation_size(t.relid)),
        pg_size_pretty(pg_database_size(current_database()))
    FROM pg_stat_user_tables t
    WHERE t.relname IN ('balls', 'commentary', 'ai_jobs', 'outbox_events', 'overs', 'innings', 'match_cycles')
    ORDER BY pg_total_relation_size(t.relid) DESC;
END;
$$ LANGUAGE plpgsql;

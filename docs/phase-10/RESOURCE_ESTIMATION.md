# Resource Estimation, Storage Benchmark & Data Retention — Phase 10.2

## 1. Isolated PostgreSQL 16 Storage Benchmark (Actual Measured Data)
Executed in an isolated `postgres:16-alpine` container (`tests/bench/storage_benchmark.sql`) with Flyway `V1–V6` schemas and representative `match_cycles`, `innings`, `overs`, `balls`, `commentary`, `ai_jobs`, and `outbox_events` (~2 outbox events per ball):

| Milestone | `balls` | `commentary` | `ai_jobs` | `outbox_events` | Total DB Size (`pg_database_size`) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **10,000 balls** | `4,832 kB` (`3,200 kB` data / `1,600 kB` idx) | `3,976 kB` | `2,976 kB` | `7,816 kB` | **28 MB** |
| **100,000 balls** | `47 MB` (`31 MB` / `15 MB`) | `38 MB` | `29 MB` | `77 MB` | **205 MB** |
| **500,000 balls** | `230 MB` (`156 MB` / `74 MB`) | `188 MB` | `144 MB` | `378 MB` | **975 MB** |
| **1,100,000 balls (Raw)** | `529 MB` (`344 MB` / `186 MB`) | `414 MB` | `315 MB` | `831 MB` | **2,155 MB (~2.15 GB)** |
| **1,100,000 balls (Post-Cleanup)** | `486 MB` (`344 MB` / `142 MB`) | `406 MB` | `24 kB` | `32 kB` | **951 MB** |

> [!WARNING]
> **38-Day Storage Verdict:** Without cleanup, `1.1M` balls (`~28,800/day * 38 days`) requires **2,155 MB (~2.15 GB)**, which **exceeds** a 1 GB Aiven Free PostgreSQL limit (**BLOCKED** if Aiven Free is 1 GB and retention is disabled). With safe cleanup of *already-published* `outbox_events` and *completed* `ai_jobs`, `1.1M` balls + `1.1M` commentary drops to **951 MB** (fits just under 1 GB, or comfortably under 5 GB).

---

## 2. Recommended Safe Data Retention Policy (Pending Approval)
- **Eligible for Cleanup (Configurable Retention, e.g., `24h`):**
  - `outbox_events` where `status = 'PUBLISHED'` AND `published_at < NOW() - INTERVAL '24 hours'`
  - `ai_jobs` where `status = 'COMPLETED'` AND `created_at < NOW() - INTERVAL '24 hours'`
- **Strictly Preserved (Never Deleted):** `balls`, `commentary`, `innings_summary`, `users`, `predictions`, `prediction_points`, `chat_messages`, `match_cycles`, `innings`, `overs`.
- **Safety Proofs:**
  - Deleting `COMPLETED` `ai_jobs` cannot regenerate commentary because `CommentaryWorker` only claims `READY`/`FAILED` jobs, and `commentary` enforces `UNIQUE(ball_id)` and `UNIQUE(match_id, ball_seq)`.
  - Deleting `PUBLISHED` `outbox_events` cannot affect WebSocket reconnect replay because `ReplayCoordinator` and `BallHistoryReader` query the authoritative `balls` table directly (`S < seq <= H`), never `outbox_events`.
- **Autovacuum & Storage Reuse:** Deleting in bounded batches (e.g., `5,000` rows/run) lets PostgreSQL `autovacuum` mark dead tuples reusable in-place without table locks (`VACUUM FULL` is avoided in live production).

---

## 3. Railway 512 MB Container JVM Benchmark (Actual Measured Data)
Tested in Docker with `--memory=512m --memory-swap=512m`, `SPRING_PROFILES_ACTIVE=prod`, HikariCP `max-pool-size=8`, and `50` simultaneous `k6` WebSocket clients over `3m00s`:
- **Initial Failure Caught:** `-XX:MaxMetaspaceSize=110m` failed on startup with `java.lang.OutOfMemoryError: Metaspace`.
- **Tuned Production Flags (`backend/Dockerfile`):**
  `-Xms128m -Xmx224m -XX:MaxMetaspaceSize=160m -XX:ReservedCodeCacheSize=48m -Xss256k -XX:+UseG1GC -XX:MaxGCPauseMillis=100 -XX:+ExitOnOutOfMemoryError`
- **Measured Results:**
  - **Peak RSS:** `427.7 MiB / 512 MiB` (steady state `415–428 MiB`, `OOM_KILLED=false`)
  - **Peak CPU:** `335.64%` during 50-client handshake burst; `1.69%–70.88%` steady state
  - **PostgreSQL Connections (`pg_stat_activity`):** `7` (under HikariCP cap `8`)

---

## 4. Groq AI Quota & Cloudflare Workers AI Feasibility
- **Observed Limit (`openai/gpt-oss-20b`):** **100 RPD** on Groq free `on_demand` tier (`rate_limit_exceeded` at 100/100).
- **Daily Demand:** `28,800` balls/day (`~265` tokens/ball = `~7.63M` tokens/day) + Chat Moderation + Ask the Match.
- **Expected Completion Rate:** `< 0.35%` genuine AI commentary on `openai/gpt-oss-20b` free tier (`~100 / 28,800`), with `CommentaryWorker` emitting honestly labeled `FALLBACK` commentary for the remainder without blocking `/ws`.
- **Batching Analysis:** Batching 10 balls/request reduces commentary calls to `2,880 RPD` while preserving per-`ballSeq` JSON array mapping, still above `100 RPD` on `openai/gpt-oss-20b` but feasible on `llama-3.1-8b-instant` (~14,400 RPD) or **Cloudflare Workers AI Free** (`10,000 neurons/day` — feasible as a secondary provider with separate developer approval).

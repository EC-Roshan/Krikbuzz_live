# Operations Runbook — Phase 10 (Krikbuzz Live)

## 1. Purpose (What & Why)
Provides repeatable operational procedures for deploying, rolling back, monitoring, backing up, and troubleshooting **Krikbuzz Live** on **Vercel**, **Railway**, **Aiven PostgreSQL**, **Aiven Valkey**, and **Groq** through **31 January 2027**.

## 2. Standard Operating Procedures (How)
- **Redeploy Backend (Railway):** Push approved commit to `main` (or click *Deploy* in Railway Dashboard) -> wait for `/api/health` (`{"status":"ok"}`).
- **Redeploy Frontend (Vercel):** Push approved commit to `main` (or *Redeploy* in Vercel Dashboard) -> verify `dist/` build and `VITE_*` env vars.
- **Rollback:** In Railway *Deployments* or Vercel *Deployments*, select the previous healthy deployment and click *Rollback* (never run destructive Flyway down-migrations).
- **Inspect Logs:**
  - Railway: `Deployments -> View Logs` (structured Spring Boot logs; secrets are never logged).
  - Aiven: `Metrics & Logs` tab for PostgreSQL connection count, disk usage, and Valkey memory/ops.
- **Rotate Secrets:**
  1. Update `JWT_SECRET`, `AI_API_KEY`, or DB password in Railway Variables and restart.
  2. To rotate `ADMIN_PASSWORD`, update `ADMIN_PASSWORD` in Railway AND update `users.password_hash` in Aiven PostgreSQL with a new BCrypt hash.
- **PostgreSQL Backup & Safe Restore:**
  - Backup: `pg_dump "$DATABASE_URL" --format=custom --no-owner -f krikbuzz_backup_$(date +%F).dump` (or use Aiven automated backups).
  - Restore (to a clean/target DB): `pg_restore --clean --if-exists --no-owner -d "$TARGET_DATABASE_URL" krikbuzz_backup_YYYY-MM-DD.dump`.
- **Monitor Quotas & Provider Downtime:**
  - **Groq HTTP 429 / Outage:** `CommentaryWorker` emits labeled `FALLBACK` commentary and retries with backoff; `/api/matches/*/chat` fails closed with `HTTP 503` by design.
  - **Aiven Disk Alert (> 80%):** Never delete `balls`; inspect `pg_stat_user_tables` and consult developer before pruning published `outbox_events`.

## 3. Responsibility, Dependencies & Acceptance Criteria
- **Responsibility:** Developer owns dashboard access and backups; Engineering Assistant maintains runbook accuracy.
- **Acceptance Criteria:** Team can redeploy, rollback, backup/restore, and diagnose quota/memory alerts using this runbook without guesswork.

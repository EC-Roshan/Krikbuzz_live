# Production Testing Plan — Phase 10

## 1. Purpose (What & Why)
Defines the mandatory verification suite executed **against the actual deployed production URLs** (Vercel + Railway + Aiven PostgreSQL + Aiven Valkey + Groq) before competition submission. No unexecuted test may be marked `PASSED`.

## 2. Test Matrix (How)
| Category | Scope & Checks | Pass Criteria |
| :--- | :--- | :--- |
| **A. API Contract** | All 10 mandatory endpoints (`/api/health`, `/auth/signup`, `/auth/login`, `/matches`, `/balls?since=`, `/predictions`, `/leaderboard`, `/chat`, `/ask`, `/simulate`) | Exact status codes (`200/201/401/403/409/422/429`) and JSON contracts |
| **B. WSS Load Test** | `k6` with `50` VUs connected to `wss://<backend>/ws?matchId=demo&since=<seq>` | `0` missing `seq`, `0` duplicates, `p50/p95/p99/max <= 1000ms` live lag, clean replay-to-live transition |
| **C. Predictions** | `0-5`, `6-10`, `11+`, concurrent duplicate `409`, over lock on 1st ball, live leaderboard | Authoritative DB points + WSS `leaderboard` event |
| **D. Chat & Valkey** | Valid `201`, abusive `422`, 6th msg in 10s -> `429`, WSS fan-out | Valkey Lua rate limiter + Groq moderation verified |
| **E. Groq AI** | Live commentary, DB-grounded `/ask`, unsupported refusal, prompt-injection refusal, retries | Zero fabricated stats; accurate completion % reported |
| **F. Frontend & PWA** | Desktop (`1440px`) & mobile (`390px`), auth, offline PWA stale label, reconnect catch-up | `0` console errors, `0` horizontal overflow |
| **G. Restart Recovery** | Developer-approved Railway restart | Users, balls, predictions, chat, and `last_seq` preserved; simulator & Valkey resume |
| **H. 60-Min Soak** | Monitor RSS, heap, CPU, Railway credits, Aiven PG connections & storage, outbox/AI backlog | Zero OOM restarts; honest credit & storage projection through 31 Jan 2027 |

## 3. Responsibility, Dependencies & Acceptance Criteria
- **Responsibility:** Engineering Assistant executes automated API/`k6`/Playwright suites; Developer approves Railway restart and reviews soak metrics.
- **Acceptance Criteria:** Every section A–H executed and recorded with `PASSED`, `FAILED`, `NOT TESTED`, or `BLOCKED` in the Final Report.

## 4. Phase 10.2 Pre-Release 512 MB Container `k6` Benchmark (`docs/k6-512m-load-results.txt`)
- **Container:** `krikbuzz_project-backend:latest` (`--memory=512m --memory-swap=512m`, `SPRING_PROFILES_ACTIVE=prod`)
- **VUs:** `50/50` connected (`ws status 101`: `100%`), `14,827` messages received, `0` missing sequences, `0` duplicate sequences
- **Live Delivery Latency:** `min=28ms`, `p50=103ms`, `avg=153ms`, `p95=368ms`, `p99=2,690ms`, `max=2,778ms` (`3,500/3,550 = 98.59% <= 1000ms`; 1 GC/CPU spike on 1 ball across 50 VUs)
- **Peak RSS:** `427.7 MiB / 512 MiB` (`OOM_KILLED=false`), **PG Connections:** `7`

# Krikbuzz Live — Verification & Testing Report

**Date:** 25 December 2026  
**Environment:** Windows 11, Java 21.0.12 LTS, Docker 29.9.2 (PostgreSQL 16 + Redis 7 + Nginx 1.27), Node.js v24.11.0, Playwright Chromium, `grafana/k6`.

---

## 1. Requirement-by-Requirement Acceptance Matrix

| Req ID | Test Case / Scope | Expected Behaviour | Actual Observed Behaviour | Status | Evidence |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **M1** | Signup, Login, JWT, FAN/ADMIN RBAC | BCrypt hash, HS256 JWT, `409` duplicate email, `400` role injection, `401`/`403` role guards | All auth unit & Testcontainers integration tests passed | **PASS** | `JwtServiceTest` (3/3), `AuthServiceTest` (3/3), `AuthAndHealthIntegrationTest` (2/2) |
| **M2** | Scoring engine, T20 lifecycle, `demo` simulator, REST APIs | Accurate overs (`8.5`), RR, RRR, extras, free-hit, monotonic `seq` across cycles, `<=3s` cadence | Unit + Testcontainers + live JAR simulator verified (`seq` monotonic, rollback clean) | **PASS** | `ScoringEngineTest` (4/4), `ScenarioGeneratorTest` (2/2), `MatchIntegrationTest` (3/3) |
| **M3** | Native `/ws`, ordered replay, gap repair, 50-client `< 1s` | No missing/duplicate `seq`, catch-up before live, `<= 1s` live delivery | `RealtimeUnitTest` (4/4), `OutboxRelayUnitTest` (1/1), `RealtimeWebSocketIntegrationTest` (1/1) passed; `k6` 50 VUs had `0` missing, `0` duplicates, `p50=94ms`, `p95=376ms`, `p99=430ms`, `max=433ms` | **PASS** | `docs/k6-load-results.txt` |
| **M4** | Over predictions (`0-5`, `6-10`, `11+`), atomic lock, `10/3/0` scoring, leaderboard | `201` accepted, `409` duplicate/locked, void incomplete overs, live leaderboard | All 9 bucket pairs, ties, concurrent duplicates & live settlement passed | **PASS** | `PredictionScoringEngineTest` (15/15), `PredictionAndLeaderboardUnitTest` (3/3), `PredictionAndLeaderboardIntegrationTest` (1/1) |
| **M5** | Moderated chat, 5/10s Redis Lua rate limit (`429`), AI abuse (`422`), fail-closed (`503`) | Atomic 5/10s limit, `422` blocked, `503` on outage, approved-only history | Unit + Testcontainers passed; live Groq (`openai/gpt-oss-20b`) returned `201` for normal chat and `422` for abusive chat | **PASS** | `ChatServiceUnitTest` (3/3), `RedisChatRateLimiterUnitTest` (1/1), `ChatIntegrationTest` (1/1), `LiveAiProviderSmokeTest` |
| **M6** | Async AI commentary, grounded Ask the Match | Grounded commentary, `FALLBACK` + retry, DB-grounded Ask, refusal & injection resistance | Live Groq verified: `AI` commentary persisted (`ball_seq` 140–142), `FALLBACK` on HTTP 429; `/ask` matched DB (`Aarav Nair 29 (15)`), refused unsupported & injection prompts | **PASS** (with Groq free-tier quota note) | `CommentaryValidatorAndWorkerUnitTest` (3/3), `AskServiceAndSummaryUnitTest` (3/3), `AiIntegrationTest` (1/1), `LiveAiProviderSmokeTest` |
| **M7** | Responsive React SPA, E2E flows, accessibility | Zero console errors, zero horizontal overflow at `1440/768/390/320px`, live UI flows | Lint, Vitest (`4/4`), `vite build`, and live Playwright E2E passed across all 4 viewports | **PASS** | `docs/screenshots/desktop-1440.png`, `tablet-768.png`, `mobile-390.png`, `mobile-320.png` |
| **G1** | Two-instance Redis Pub/Sub cross-node fan-out | Two backend nodes via Redis deliver same balls without duplicates; chat propagates; reconnect & Redis pause recover | Instances `8081` & `8082` delivered identical `seq` (`210..213`, `0` gaps/dups), `8081` chat arrived on `8082`, reconnect `since=211` got `[212,213,214]`, Redis pause/unpause synced at `209` | **PASS** | Live 2-instance verification |
| **G2** | AI innings summary with 3 grounded highlights | 3 verified highlights persisted and broadcast on innings completion | `AskServiceAndSummaryUnitTest` passed + `LiveAiProviderSmokeTest` verified 3 live Groq highlights | **PASS** | `AskServiceAndSummaryUnitTest`, `LiveAiProviderSmokeTest` |
| **Bonus A** | Voice Ask the Match | Browser speech recognition -> text -> Ask API, typed fallback, unsupported indicator | Implemented in `AskMatchPanel.tsx`; verified in Vitest (`AskMatchPanel.test.tsx`, 2/2) | **PASS** | `frontend/src/features/ai/AskMatchPanel.test.tsx` |
| **Bonus B** | Opt-in Wicket Web Push notifications | VAPID server config, persistent push subscriptions, SW push handler | Not implemented (requires `V7` migration + VAPID server keys) | **NOT IMPLEMENTED** | — |
| **Bonus PWA** | Offline PWA shell & IndexedDB scorecard | Manifest, SW shell cache (no `/api` caching), IndexedDB snapshot, stale label, reconnect catch-up | Verified via Nginx same-origin proxy (`8088`) in Playwright `offline-pwa.spec.ts` (`1/1` passed in `5.8s`) | **PASS** | `frontend/e2e/offline-pwa.spec.ts` |

---

## 2. Automated Test Summary

- **Backend (`.\mvnw.cmd clean verify`):** `58` tests run — `57` passed, `0` failures, `0` errors, `1` skipped when `AI_API_KEY` is unset.
- **Live AI Smoke Test (`LiveAiProviderSmokeTest` with Groq `openai/gpt-oss-20b`):** **1/1 passed** (`3.111s`) covering normal & abusive moderation, Ask intent classification, and 3-highlight innings summary.
- **Frontend (`npm run lint`, `npm test`, `npm run build`):**
  - ESLint: **0 errors, 0 warnings**
  - Vitest: **3/3 files, 4/4 tests passed** (`matchStore.test.ts`, `PredictionPanel.test.tsx`, `AskMatchPanel.test.tsx`)
  - Production Build (`tsc -b && vite build`): **PASSED**
- **Playwright E2E:**
  - `match-centre.spec.ts`: **1/1 passed** (`6.4s`), `0` console errors, `0` horizontal overflow at `1440px`, `768px`, `390px`, `320px`.
  - `offline-pwa.spec.ts` (against Nginx same-origin proxy + `frontend/dist`): **1/1 passed** (`5.8s`).

---

## 3. 50-Client `k6` WebSocket Benchmark (`docs/k6-load-results.txt`)

- **Scenario:** `per-vu-iterations`, `50` simultaneous VUs, `1` sustained `3m00s` session per VU.
- **Checks:** `2,700 / 2,700` passed (`100.00%`) — `50/50` `ws status 101`, `2,650/2,650` `live ball delivered within 1000ms`.
- **Completeness:** `20,900` total WS messages (`7,450` historical replay + `2,650` live ball deliveries across 50 VUs), `0` missing sequences, `0` duplicate sequences.
- **Live Delivery Latency (`ws_live_delivery_lag_ms`):**
  - `min`: `42 ms`
  - `p50 (med)`: `94 ms`
  - `avg`: `122.18 ms`
  - `p95`: `376 ms`
  - `p99`: `430 ms`
  - `max`: `433 ms`

---

## 4. Defects Found & Fixed

1. **SnakeYAML Unquoted Colon (`application.yml`, `application-test.yml`):** Quoted `"krikbuzz:match:"`.
2. **Mockito Re-Stubbing (`ChatIntegrationTest.java`):** Switched to `doReturn(...).when(...)`.
3. **Playwright Strict-Mode Locators (`match-centre.spec.ts`):** Scoped `LIVE` and `Sign In` locators.
4. **`k6` Replay vs Live Mixing (`tests/load/websocket.js`):** Switched to `per-vu-iterations` (`1` iter/VU) and separated `ws_replay_msgs` from `ws_live_delivery_lag_ms`.
5. **Production Compose Env Mapping (`docker-compose.prod.yml`):** Fixed `CORS_ALLOWED_ORIGINS` -> `ALLOWED_ORIGIN`, `SPRING_DATA_REDIS_URL`, `AI_TIMEOUT`, and `SIMULATOR_INTERVAL_MS` to match `application.yml` bindings (discovered during Nginx same-origin PWA verification).

---

## 5. Quota Assessment, Security & Admin Rotation

- **Live AI Quota (~28,800 deliveries/day at 1 ball/3s):** Live Groq testing (`openai/gpt-oss-20b`) confirmed `AI` commentary works but hits Groq free-tier HTTP `429` RPM/TPD limits under continuous commentary load. `CommentaryWorker` safely emits labeled `FALLBACK` commentary and schedules retries without blocking the simulator or WebSocket delivery. Production 24/7 AI commentary at 28,800 balls/day requires a paid-tier Gemini/Groq quota or batched/event-filtered AI commentary.
- **`.env` History:** `git log --all --full-history -- .env` returned empty (never committed).
- **Admin Credential Rotation:** `AdminBootstrapRunner` only inserts `ADMIN_EMAIL` if absent; rotate an existing admin's password by updating `users.password_hash` in PostgreSQL with a fresh BCrypt hash.

---

## 6. Pre-Release Production Docker & Quota Verification

- **Production Docker Images (`docker compose -f docker-compose.prod.yml build`):** Multi-stage `backend/Dockerfile` (`krikbuzz_project-backend:latest`) and `frontend/Dockerfile` (`krikbuzz_project-web:latest`) built cleanly with `.dockerignore` excluding `target/`, `node_modules/`, `dist/`, `.env*`, and `test-results/`.
- **Production Stack Smoke Test (`docker-compose.prod.yml` on port `8090`):**
  - `GET /api/health` -> `{"status":"ok"}`
  - `POST /api/auth/login` with rotated 24-char `ADMIN_PASSWORD` -> `role=ADMIN`
  - `POST /api/matches/demo/simulate` -> `seq=2`, `GET /api/matches/demo/scorecard` -> `lastSeq=5`
  - `postgres` and `redis` isolated on internal Docker bridge network (`internal`) with no public host ports.
- **Simulator Cadence:** `SimulatorScheduler` uses `@Scheduled(fixedDelayString = "${app.simulator.interval-ms:2500}")`. With `3000 ms`, DB transaction overhead yielded `3067–3085 ms` inter-ball deltas; default `SIMULATOR_INTERVAL_MS` is now `2500` across `application.yml`, `SimulatorScheduler.java`, `docker-compose.prod.yml`, `.env.example`, and `.env` to guarantee `<= 3000 ms` per delivery.
- **Groq Quota Assessment (`openai/gpt-oss-20b`):** Live API check returned `rate_limit_exceeded` (`Limit: 100 RPD` on Groq free `on_demand` tier). At `28,800` balls/day, sustaining 100% live AI commentary, moderation, and Ask the Match through 31 Jan 2027 requires either upgrading to Groq Dev Tier / Gemini Tier-1 (`>= 30,000 RPD`), or switching `AI_MODEL` to a higher-RPD model (`llama-3.1-8b-instant` at ~14,400 RPD) combined with event-filtered/batched commentary while keeping moderation + Ask the Match prioritized and `FALLBACK` commentary active when quota is throttled.

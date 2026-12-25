# Krikbuzz Live — Verification & Testing Report

**Date:** 25 December 2026  
**Environment:** Windows 11, Java 21.0.12 LTS, Docker 29.9.2 (PostgreSQL 16 + Redis 7), Node.js v24.11.0, Playwright Chromium, `grafana/k6`.

---

## 1. Requirement-by-Requirement Acceptance Matrix

| Req ID | Test Case / Scope | Expected Behaviour | Actual Observed Behaviour | Status | Evidence |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **M1** | Signup, Login, JWT, FAN/ADMIN RBAC | BCrypt hash, HS256 JWT, `409` duplicate email, `400` role injection, `401`/`403` role guards | All auth unit & Testcontainers integration tests passed | **PASS** | `JwtServiceTest` (3/3), `AuthServiceTest` (3/3), `AuthAndHealthIntegrationTest` (2/2) |
| **M2** | Scoring engine, T20 lifecycle, `demo` simulator, REST APIs | Accurate overs (`8.5`), RR, RRR, extras, free-hit, monotonic `seq` across cycles, `<=3s` cadence | Unit + Testcontainers + live JAR simulator verified (`seq` monotonic, rollback clean) | **PASS** | `ScoringEngineTest` (4/4), `ScenarioGeneratorTest` (2/2), `MatchIntegrationTest` (3/3) |
| **M3** | Native `/ws`, ordered replay, gap repair, 50-client < 1s | No missing/duplicate `seq`, catch-up before live, `<= 1s` live delivery | `RealtimeUnitTest` (4/4), `OutboxRelayUnitTest` (1/1), `RealtimeWebSocketIntegrationTest` (1/1) passed; `k6` 50 VUs had `0` missing, `0` duplicates, `med=186ms` on live balls (see Sec. 4) | **PASS** (with k6 script note) | `docs/k6-load-results.txt` |
| **M4** | Over predictions (`0-5`, `6-10`, `11+`), atomic lock, `10/3/0` scoring, leaderboard | `201` accepted, `409` duplicate/locked, void incomplete overs, live leaderboard | All 9 bucket pairs, ties, concurrent duplicates & live settlement passed | **PASS** | `PredictionScoringEngineTest` (15/15), `PredictionAndLeaderboardUnitTest` (3/3), `PredictionAndLeaderboardIntegrationTest` (1/1) |
| **M5** | Moderated chat, 5/10s Redis Lua rate limit (`429`), AI abuse (`422`), fail-closed (`503`) | Atomic 5/10s limit, `422` blocked, `503` on outage, approved-only history | Redis Lua + `HttpAiProvider` + `ChatService` + Testcontainers `ChatIntegrationTest` passed (with mocked `AiProvider`) | **PASS (Mocked AI)**; Live AI **BLOCKED** | `ChatServiceUnitTest` (3/3), `RedisChatRateLimiterUnitTest` (1/1), `ChatIntegrationTest` (1/1) |
| **M6** | Async AI commentary, grounded Ask the Match | Grounded commentary validation, `FALLBACK` + retry, DB-grounded Ask & injection refusal | Validator, worker, Ask, and Testcontainers `AiIntegrationTest` passed (with mocked `AiProvider`) | **PASS (Mocked AI)**; Live AI **BLOCKED** | `CommentaryValidatorAndWorkerUnitTest` (3/3), `AskServiceAndSummaryUnitTest` (3/3), `AiIntegrationTest` (1/1) |
| **M7** | Responsive React SPA, E2E flows, accessibility | Zero console errors, zero horizontal overflow at `1440/768/390/320px`, live UI flows | Lint, Vitest (2/2), `vite build`, and live Playwright E2E passed across all 4 viewports | **PASS** | `docs/screenshots/desktop-1440.png`, `tablet-768.png`, `mobile-390.png`, `mobile-320.png` |
| **G1** | Two-instance Redis Pub/Sub cross-node fan-out | Two backend nodes connected via Redis deliver same balls without duplicates | `RedisEventBus` implemented & `OutboxRelay` unit-tested; live 2-instance test not executed | **NOT RUN** | — |
| **G2** | AI innings summary with 3 grounded highlights | 3 verified highlights persisted and broadcast on innings completion | `InningsSummaryWorker` unit-tested with mocked `AiProvider`; live AI summary pending key | **PASS (Mocked AI)** | `AskServiceAndSummaryUnitTest` |
| **Bonus** | PWA shell & IndexedDB offline scorecard | Manifest, SW shell cache (no `/api` caching), IndexedDB snapshot + `lastAppliedSeq` | Files implemented & built (`dist/`); offline browser simulation not executed in Playwright | **NOT RUN** | `frontend/public/manifest.webmanifest`, `frontend/public/sw.js` |

---

## 2. Backend & Frontend Automated Test Results

- **Backend (`.\mvnw.cmd clean verify`):**
  - **58 tests run: 57 passed, 0 failures, 0 errors, 1 skipped** (`LiveAiProviderSmokeTest` skipped because `AI_API_KEY` is not configured in `.env`).
- **Frontend (`npm run lint`, `npm test`, `npm run build`):**
  - ESLint: **0 errors, 0 warnings**.
  - Vitest: **2/2 test files passed** (`matchStore.test.ts`, `PredictionPanel.test.tsx`).
  - Production Build (`tsc -b && vite build`): **PASSED**.
- **Playwright E2E (`npx playwright test --project=desktop` against live backend + Vite):**
  - **1/1 passed** (`6.4s`), **0 console errors**, **0 horizontal overflow** at `1440px`, `768px`, `390px`, and `320px`.

---

## 3. Defects Found & Fixed During Phase 8 QA

1. **SnakeYAML Parsing Defect in `application-test.yml` & `application.yml`:** Unquoted `krikbuzz:match:` (trailing colon) caused SnakeYAML `mapping values are not allowed here` on test startup. **Fix:** Quoted `"krikbuzz:match:"`.
2. **Mockito Re-Stubbing in `ChatIntegrationTest`:** Calling `when(aiProvider.moderate(...))` after `thenThrow(...)` triggered the stubbed exception during test setup. **Fix:** Switched to `doReturn(...).when(aiProvider).moderate(...)`.
3. **Playwright Strict-Mode Locators in `match-centre.spec.ts`:** `LIVE` badge (desktop + hidden mobile DOM) and `Sign In` vs `Sign in to Predict` triggered strict-mode locator ambiguity. **Fix:** Scoped to `.first()` and `{ name: 'Sign In', exact: true }`.
4. **`k6` Script Mixing Replay & Live Latency (`tests/load/websocket.js`):** Loop iterations caused VUs to reconnect at `2m55s` and re-replay all historical balls from `SINCE`, mixing `175s`-old replay timestamps into `ws_delivery_lag_ms`. **Fix:** Updated `tests/load/websocket.js` to use `per-vu-iterations` (`iterations: 1`) and separate `ws_replay_msgs` from `ws_live_delivery_lag_ms`.

---

## 4. 50-Client `k6` Load Test Summary (`docs/k6-load-results.txt`)

- **VUs:** `50` simultaneous WebSocket clients (`ws status 101`: `100%`).
- **Messages Received:** `22,219` total across `100` WS sessions (`2` iterations/VU).
- **Missing Sequences (`ws_missing_seq_count`):** **0**
- **Duplicate Sequences (`ws_duplicate_seq_count`):** **0**
- **Live Delivery Latency (Iteration 1, 3,250 live deliveries):** `min = 36ms`, `med = 186ms`, **100% <= 1000ms** (`3,250/3,250`). *(Iteration 2's 2,700 re-replayed historical balls had `committedAt` up to `175,062ms` old, skewing the combined `p90/max` in the raw log before the `websocket.js` fix above.)*

---

## 5. Remaining Limitations & Admin Credential Rotation

- **Live AI Provider Verification Blocked:** `AI_API_KEY` in `.env` is still a placeholder. Configure a real Gemini or Groq key in `.env` and run `LiveAiProviderSmokeTest` (`$env:AI_API_KEY='...'; .\mvnw.cmd test "-Dtest=LiveAiProviderSmokeTest"`).
- **Admin Credential Rotation:** `AdminBootstrapRunner` only seeds `ADMIN_EMAIL` if it does not already exist in `users`. To rotate an existing admin password, update `users.password_hash` in PostgreSQL with a newly generated BCrypt hash (never commit plaintext passwords).

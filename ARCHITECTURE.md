# Krikbuzz Live — Architecture

**Current Implementation State:** Phase 2 (Modular Monolith: Auth, Cricket Domain, Scoring Engine, Simulator, Outbox/AI Job Persistence).

---

## Module Structure (`com.krikbuzz.live`)

| Package | Responsibility |
| :--- | :--- |
| `auth` & `user` | `User` entity, `Role` (`FAN`, `ADMIN`), BCrypt hashing, `JwtService` (HS256), `JwtAuthenticationFilter`, `AdminBootstrapRunner` |
| `match` | `Match`, `MatchCycle`, `Innings`, `Over`, `Ball` (with immutable `ScoreAfterSnapshot` JSONB), `Team`, `Player`, `PlayerInningsStats`, `MatchService`, `MatchController` |
| `scoring` | Pure, side-effect-free `ScoringEngine`, `ScoreState`, `DeliveryCommand`, `DeliveryOutcome`, `DeliveryType`, `ExtraType`, `DismissalType` |
| `simulator` | `SimulatorScheduler` (DB-leased `simulator_lease` + `next_due_at` guard) and `ScenarioGenerator` (seeded `Random` support) |
| `realtime` | `MatchWebSocketHandler`, `MatchHandshakeInterceptor`, `MatchSessionRegistry`, `ClientSession`, `SessionWriter`, `ReplayCoordinator`, `MatchEventDispatcher`, `OutboxRelay`, `OutboxClaimService`, `RedisEventBus`, `HighWaterReconciler`, `BallHistoryReader`, `RealtimeMetrics` |
| `prediction` | `Prediction`, `PredictionPoints`, `PredictionBucket`, `PredictionStatus`, `PredictionScoringEngine`, `PredictionService`, `PredictionSettlementService`, `PredictionController` |
| `leaderboard` | `LeaderboardService` (competition ranking from `prediction_points`), `LeaderboardController`, `LeaderboardDtos` |
| `chat` | `ChatMessage`, `ChatRateLimiter`, `RedisChatRateLimiter` (Lua 5/10s), `ModerationService`, `ChatPersistenceService`, `ChatService`, `ChatController` |
| `ai` | `AiProvider`, `HttpAiProvider` (Gemini / Groq), `AiProperties`, `AiJobClaimService`, `CommentaryWorker`, `CommentaryValidator`, `CommentaryService`, `StatsService`, `AskService`, `AskController`, `InningsSummaryWorker` |
| `config` & `exception` | `SecurityConfig`, typed `@ConfigurationProperties`, `ApiExceptionHandler` (`{"error":{"code":...,"message":...}}`) |
| `frontend` | React 18 + TypeScript + Vite SPA, `useMatchRealtime` (native WS + `lastAppliedSeq` + gap repair), `useMatchStore` (bounded state), Recharts analytics, IndexedDB offline snapshot, PWA shell |

---

## Database Migrations (Flyway)

- `V1__foundation.sql`: `users` (unique normalized email, `FAN`/`ADMIN` check), `matches` (`demo` row seeded, `last_seq >= 0`).
- `V2__cricket_domain.sql`: `teams`, `players`, `match_cycles`, `innings`, `overs`, `balls` (`UNIQUE(match_id, seq)`), `player_innings_stats` (`UNIQUE(innings_id, player_id)`), `simulator_lease`, plus 2 seeded teams (11 players each).
- `V3__outbox_and_ai_jobs.sql`: `outbox_events` and `ai_jobs` with due-time indexes.
- `V4__participation.sql`: `predictions` (`UNIQUE(user_id, over_id)`) and `prediction_points` (`UNIQUE(prediction_id)`).
- `V5__chat.sql`: `chat_messages` (`APPROVED` only, `1..500` chars, `(match_id, created_at DESC, id DESC)` index).
- `V6__ai_commentary_and_summaries.sql`: `commentary`, `innings_summary`, `ai_cache`, and `ai_jobs.claim_token`.

---

## Transactional Ball Pipeline (`MatchService.advanceMatch`)

```mermaid
flowchart LR
    T[SimulatorScheduler / ADMIN POST] --> L1[Lock matches row]
    L1 --> D{Due slot ok?}
    D -->|No| Skip[Return empty]
    D -->|Yes| L2[Lock current over row]
    L2 --> SE[Pure ScoringEngine.apply]
    SE --> W[Persist Ball + ScoreAfterSnapshot + Stats + Over/Innings/Cycle]
    W --> O[Insert OutboxEvent + AiJob]
    O --> C[Commit Transaction]
```

- **No External I/O Under Lock:** No LLM, Redis Pub/Sub, or WebSocket send occurs inside the database transaction.
- **Monotonic Sequence Across Cycles:** When Innings 2 finishes (target reached, 10 wickets, or 120 legal balls), `MatchCycle` is marked `COMPLETED` with winner/tie and a new `MatchCycle` starts automatically without resetting `matches.last_seq`.
- **Intentional Cricket Simplifications:** Extras are `WIDE` (+1) and `NO_BALL` (+1 + optional bat runs, sets `freeHit` until next legal ball); dismissals are `BOWLED` and `CAUGHT` (0 runs, never generated on a free hit); byes/leg-byes are omitted.

---

## Verification Status (Phase 9 Production Readiness)

- **Backend (`.\mvnw.cmd clean verify`):** `58` tests run — `57` passed, `0` failures, `0` errors; `LiveAiProviderSmokeTest` **1/1 passed** (`3.111s`) when run with live Groq (`openai/gpt-oss-20b`).
- **Frontend & E2E:** ESLint (`0` errors), Vitest (`3/3` files, `4/4` tests), `vite build` passed; Playwright `match-centre.spec.ts` (`1/1`, `0` console errors, `0` horizontal overflow at `1440/768/390/320px`) and `offline-pwa.spec.ts` (`1/1` via Nginx same-origin proxy).
- **50-Client `k6` WebSocket Benchmark (3m00s, 1 iter/VU):** `50/50` connected, `20,900` messages (`7,450` replay + `2,650` live ball deliveries), `0` missing, `0` duplicates, live lag `min=42ms`, `p50=94ms`, `p95=376ms`, `p99=430ms`, `max=433ms` (`100% <= 1000ms`).
- **Two-Instance Redis Pub/Sub (`G1`):** Verified on `8081` & `8082` (identical `seq` `210..213`, `0` gaps/duplicates, cross-instance chat delivery, reconnect catch-up, Redis pause/unpause recovery).
- **Production Deployment:** Multi-stage `backend/Dockerfile` & `frontend/Dockerfile`, same-origin `frontend/nginx.conf`, isolated `docker-compose.prod.yml`, `deploy/Caddyfile`, and `.github/workflows/ci.yml`.
- **Detailed Evidence:** See [docs/TESTING_REPORT.md](docs/TESTING_REPORT.md).

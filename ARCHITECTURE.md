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
| `ai` | `AiJob` persistence (Phase 2); `CommentaryWorker`, `AskService`, `ModerationService` (Phase 5) |
| `config` & `exception` | `SecurityConfig`, typed `@ConfigurationProperties`, `ApiExceptionHandler` (`{"error":{"code":...,"message":...}}`) |

---

## Database Migrations (Flyway)

- `V1__foundation.sql`: `users` (unique normalized email, `FAN`/`ADMIN` check), `matches` (`demo` row seeded, `last_seq >= 0`).
- `V2__cricket_domain.sql`: `teams`, `players`, `match_cycles`, `innings`, `overs`, `balls` (`UNIQUE(match_id, seq)`), `player_innings_stats` (`UNIQUE(innings_id, player_id)`), `simulator_lease`, plus 2 seeded teams (11 players each).
- `V3__outbox_and_ai_jobs.sql`: `outbox_events` and `ai_jobs` with due-time indexes.
- `V4__participation.sql`: `predictions` (`UNIQUE(user_id, over_id)`) and `prediction_points` (`UNIQUE(prediction_id)`).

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

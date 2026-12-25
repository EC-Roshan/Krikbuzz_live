# Krikbuzz Live

**A real-time, AI-powered cricket match centre — BuildScale Full Stack Developer (Build).**

**Owner:** Roshanlal Maddheshiya (solo)  
**Current Phase:** Phase 4 Complete (Over Predictions, Atomic Over Locking, Idempotent Settlement, Live Leaderboard & WS Leaderboard Broadcast).

---

## Implemented Modules & Endpoints

| Phase | Implemented Functionality | Endpoints |
| :--- | :--- | :--- |
| **Phase 1 (M1)** | Spring Boot `4.2.1` (Java 21), Flyway `V1`, BCrypt, stateless HS256 JWT, `FAN`/`ADMIN` RBAC, `ADMIN` env bootstrap | `GET /api/health`<br>`POST /api/auth/signup`<br>`POST /api/auth/login` |
| **Phase 2 (M2)** | Flyway `V2`/`V3`, pure `ScoringEngine`, transactional `MatchService`, fenced `SimulatorScheduler` (<=3s cadence), `MatchCycle` looping without resetting `seq` | `GET /api/matches`<br>`GET /api/matches/:id/balls?since=`<br>`GET /api/matches/:id/scorecard`<br>`POST /api/matches/:id/simulate` (`ADMIN`) |
| **Phase 3 (M3 / G1)** | Native `WebSocket` `/ws?matchId=&since=`, subscribe-before-watermark `ReplayCoordinator`, bounded `SessionWriter`, `OutboxRelay` (`SKIP LOCKED`), `RedisEventBus`, `HighWaterReconciler` | `WS /ws?matchId=demo&since=0` |
| **Phase 4 (M4)** | Flyway `V4`, over predictions (`0-5`, `6-10`, `11+`), `matches -> overs` locking, `10/3/0` settlement + `prediction_points` ledger, competition-ranked cycle leaderboard & WS `leaderboard` events | `POST /api/matches/:id/predictions`<br>`GET /api/matches/:id/leaderboard` |
| **Pending (Phases 5–7)** | Moderated Chat (M5), Grounded AI Commentary & Ask (M6), React+TS Frontend (M7) | — |

---

## Local Setup & Commands

Prerequisites: **Java 21**, **Docker & Docker Compose** (for PostgreSQL 16 + Redis 7).

1. **Configure environment variables:**
   Copy `.env.example` to `.env` locally (never commit `.env`).
2. **Start PostgreSQL and Redis:**
   ```bash
   docker compose up -d postgres redis
   ```
3. **Run the backend (from `backend/`):**
   ```powershell
   # Windows PowerShell
   $env:JAVA_HOME='D:\java jdk\jdk-21.0.12'
   .\mvnw.cmd spring-boot:run
   ```
   ```bash
   # Linux / macOS
   ./mvnw spring-boot:run
   ```
4. **Run unit tests (no Docker required):**
   ```powershell
   cd backend
   .\mvnw.cmd test "-Dtest=JwtServiceTest,AuthServiceTest,ScoringEngineTest,ScenarioGeneratorTest"
   ```
5. **Run full test suite including Testcontainers (requires Docker):**
   ```powershell
   cd backend
   .\mvnw.cmd test
   ```

---

## Engineering Documentation

Full design specifications and diagrams are in [Krikbuzz_Live_Complete_Engineering_Documentation](Krikbuzz_Live_Complete_Engineering_Documentation/README.md) and [ARCHITECTURE.md](ARCHITECTURE.md).

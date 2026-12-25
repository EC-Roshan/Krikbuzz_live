# Krikbuzz Live

**A real-time, AI-powered cricket match centre — BuildScale Full Stack Developer (Build).**

**Owner:** Roshanlal Maddheshiya (solo)  
**Current Phase:** Phase 9 Complete (Full-Stack Krikbuzz Live + Live AI, 50-Client `k6`, Two-Instance Redis G1, Offline PWA, Voice Ask, Production Docker/Nginx/CI).

---

## Implemented Modules & Endpoints

| Phase | Implemented Functionality | Endpoints |
| :--- | :--- | :--- |
| **Phase 1 (M1)** | Spring Boot `4.2.1` (Java 21), Flyway `V1`, BCrypt, stateless HS256 JWT, `FAN`/`ADMIN` RBAC, `ADMIN` env bootstrap | `GET /api/health`<br>`POST /api/auth/signup`<br>`POST /api/auth/login` |
| **Phase 2 (M2)** | Flyway `V2`/`V3`, pure `ScoringEngine`, transactional `MatchService`, fenced `SimulatorScheduler` (<=3s cadence), `MatchCycle` looping without resetting `seq` | `GET /api/matches`<br>`GET /api/matches/:id/balls?since=`<br>`GET /api/matches/:id/scorecard`<br>`POST /api/matches/:id/simulate` (`ADMIN`) |
| **Phase 3 (M3 / G1)** | Native `WebSocket` `/ws?matchId=&since=`, subscribe-before-watermark `ReplayCoordinator`, bounded `SessionWriter`, `OutboxRelay` (`SKIP LOCKED`), `RedisEventBus`, `HighWaterReconciler` | `WS /ws?matchId=demo&since=0` |
| **Phase 4 (M4)** | Flyway `V4`, over predictions (`0-5`, `6-10`, `11+`), `matches -> overs` locking, `10/3/0` settlement + `prediction_points` ledger, competition-ranked cycle leaderboard & WS `leaderboard` events | `POST /api/matches/:id/predictions`<br>`GET /api/matches/:id/leaderboard` |
| **Phase 5 (M5)** | Flyway `V5`, atomic Redis Lua sliding-window (`5/10s` -> `429`), fail-closed Gemini/Groq AI moderation (`422`/`503`), cursor-paginated history & WS `chat` broadcast | `POST /api/matches/:id/chat`<br>`GET /api/matches/:id/chat` |
| **Phase 6 (M6 / G2)** | Flyway `V6`, async `CommentaryWorker` (`ai_cache`, `CommentaryValidator`, labeled `FALLBACK` + retry), grounded `AskService` (`StatsService` whitelist + refusal), `InningsSummaryWorker` (3 highlights) | `POST /api/matches/:id/ask`<br>`GET /api/matches/:id/commentary` |
| **Phase 7 (M7 / Bonus)** | React + TypeScript + Vite + Tailwind CSS + Recharts + Zustand + TanStack Query SPA, native `/ws` client with `lastAppliedSeq` + gap repair, IndexedDB offline scorecard + PWA shell | `http://localhost:5173` |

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
6. **Run the frontend (from `frontend/`):**
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
7. **Production Deployment (Same-Origin Nginx + PostgreSQL + Redis):**
   ```bash
   docker compose -f docker-compose.prod.yml up -d --build
   ```
   For HTTPS/WSS with Caddy, configure `DOMAIN` in `deploy/Caddyfile`.
8. **Verification Status:**
   - Backend `.\mvnw.cmd clean verify`: **57/58 passed** (1 skipped when `AI_API_KEY` unset); `LiveAiProviderSmokeTest` **1/1 passed** (`3.111s`) with live Groq (`openai/gpt-oss-20b`).
   - Frontend: ESLint (`0` errors), Vitest (`3/3` files, `4/4` tests including Voice Ask), `vite build` passed, Playwright E2E (`match-centre.spec.ts` `1/1` across `1440/768/390/320px`, `offline-pwa.spec.ts` `1/1` via Nginx same-origin proxy).
   - `k6` 50-client 3-minute WebSocket benchmark: `50/50` connected, `0` missing, `0` duplicates, live lag `p50=94ms`, `p95=376ms`, `p99=430ms`, `max=433ms`.
   - Two-instance Redis Pub/Sub (`G1`, ports `8081` & `8082`): verified identical `seq`, cross-instance chat broadcast, reconnect recovery, and Redis pause/unpause recovery.
   - Full QA evidence and screenshots are in [docs/TESTING_REPORT.md](docs/TESTING_REPORT.md).

---

## Engineering Documentation

Full design specifications and diagrams are in [Krikbuzz_Live_Complete_Engineering_Documentation](Krikbuzz_Live_Complete_Engineering_Documentation/README.md) and [ARCHITECTURE.md](ARCHITECTURE.md).

# Krikbuzz Live

**A real-time, AI-powered cricket match centre — BuildScale Full Stack Developer (Build).**

**Owner:** Roshanlal Maddheshiya (solo)  
**Status:** Design baseline, 22 December 2026. The implementation, deployment and tests are not yet complete. Replace planned commands and links with verified ones before submission.

Krikbuzz Live uses an always-live fictional T20 demo match to demonstrate fast score delivery, ordered reconnection, over predictions, safe fan chat and match-grounded AI. It is simulated cricket, not an official feed or a real-money contest.

![Proposed system architecture](diagrams/system_context.png)

## Planned functionality and acceptance gates

| Requirement | Planned functionality | Verification |
|---|---|---|
| M1 | Signup/login, JWT, FAN and ADMIN | Auth contract and role tests |
| M2 | Persist every delivery; correct scorecard | Cricket engine fixtures, restart |
| M3 | Native WS, missed-ball replay | 50 clients with each ball within 1 second; gap checks |
| M4 | Over predictions, server lock, leaderboard | Concurrent requests, all bucket scores |
| M5 | Live safe chat, 5 per 10s | Rate limit, 422 abuse and outage tests |
| M6 | Async AI commentary, grounded Ask | Model output validation, data-only answers, failure tests |
| M7 | Responsive and accessible UI | Browser tests, stale/error/loading states |
| G1 / G2 | Two Redis-connected hubs, 3 highlights | Cross-node and completed-innings tests |
| Bonus | Offline PWA, wicket push, voice Ask | Live capability test |

No item is claimed passed until measured. Required live link: **pending deployment**. Must stay available through 31 January 2027. Submission deadline: 27 December 2026, 11:59 PM IST.

## Stack

- **Java 21 LTS + Spring Boot 4.2.1**; Spring MVC, Spring Security, Spring Data JPA, native WebSocket, Flyway, Actuator.
- **PostgreSQL**: durable event history, constraints, match snapshots. **Redis**: pub/sub and atomic rolling rate limits.
- **Spring AI 2.1.1** (compatible baseline) with Gemini / Groq adapter; durable async jobs. Verify versions resolve before building.
- **React + TypeScript + Vite**, Tailwind CSS, shadcn/ui, Zustand, TanStack Query, Recharts; Workbox and IndexedDB.
- **JUnit, Testcontainers, MockMvc, k6, Playwright**, Docker Compose, GitHub Actions.

## Proposed repository structure

~~~text
krikbuzz-live/
  backend/               Spring Boot source, migrations, tests, Maven wrapper
  frontend/              React TypeScript SPA and tests
  infrastructure/        Deployment configuration
  tests/load/            k6 WebSocket / throughput tests
  docs/                  PRD, SRS, HLD, LLD, database, API, security, test plan
  diagrams/              Architecture and flow figures
  docker-compose.yml     Local PostgreSQL and Redis
  .env.example           Placeholder names only
  README.md
  ARCHITECTURE.md
~~~

## Planned local setup (confirm when scaffolded)

Prerequisites: Java 21, Node.js LTS compatible with pinned Vite, Git, Docker and Docker Compose. No external live cricket API is needed.

1. Clone **your own public repository** created after 21 December, 12 AM, and open it locally. The remote link is not yet supplied.
2. Copy the future .env.example to .env locally. Do not commit the latter. Configure credentials in server secret storage, never frontend variables.
3. Start PostgreSQL and Redis:

~~~bash
docker compose up -d postgres redis
~~~

4. Run backend. From backend/:

~~~bash
./mvnw spring-boot:run
~~~

Windows PowerShell: use .\mvnw.cmd spring-boot:run. Use Flyway migrations and Hibernate validation; do not auto-drop the schema. Expected local port: 8080.

5. Run frontend. From frontend/:

~~~bash
npm ci
npm run dev
~~~

Expected Vite dev port: 5173. Configure the API / WS proxy or strict CORS. These are **planned commands**, not tested commands; update them to match the actual scaffold.

6. Verify:

~~~bash
curl http://localhost:8080/api/health
~~~

Expected response when healthy: HTTP 200 and {"status":"ok"}. The simulator must generate a committed event at least every 3 seconds and loop the demo match.

### Environment contract (proposed)

| Name | Location / purpose |
|---|---|
| SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME, SPRING_DATASOURCE_PASSWORD | Backend, PostgreSQL connection |
| SPRING_DATA_REDIS_URL | Backend, shared Redis |
| JWT_SECRET | Backend, random strong signing secret (HS256 >=32 bytes; no sample value) |
| ADMIN_EMAIL, ADMIN_PASSWORD | Server-only bootstrap; no admin self-signup |
| GEMINI_API_KEY, GROQ_API_KEY | Server-only model provider(s) |
| AI_PROVIDER, AI_MODEL | Model selection, configurable and verified |
| SIMULATOR_ENABLED, SIMULATOR_INTERVAL_MS | Producer profile; interval 3000 or lower |
| ALLOWED_ORIGIN | Trusted UI origin |
| VAPID_PUBLIC_KEY, VAPID_PRIVATE_KEY, VAPID_SUBJECT | Optional push; private key server-only |
| VITE_API_BASE_URL | Public URL only, no secrets |

Explicitly bind variables in application.yml or provider config before running. Use protected deployment settings and private DB/Redis endpoints; never send keys in chat.

## Required evaluator contract

| Method | Route |
|---|---|
| GET | /api/health |
| POST | /api/auth/signup |
| POST | /api/auth/login |
| GET | /api/matches |
| GET | /api/matches/:id/balls?since=0 |
| WS | /ws?matchId=demo&since=0 |
| POST | /api/matches/:id/predictions |
| GET | /api/matches/:id/leaderboard |
| POST | /api/matches/:id/chat |
| POST | /api/matches/:id/ask |
| POST | /api/matches/:id/simulate (ADMIN) |

Example signup body: {"email":"fan@example.test","password":"example-Strong-123","name":"Demo Fan"}.
Expected successful signup/login: {"token":"<JWT>","user":{...}}. No role can be supplied to signup.
Prediction: {"innings":1,"over":10,"bucket":"6-10"} uses nearest open over in current cycle. Use Authorization: Bearer <token> for protected APIs. Chat moderation returns 422 for abuse, 429 for limit; Ask returns {"answer":"..."}.

Match demo sequence is persistent across cycles. Each raw ball message has top-level type "ball" and increasing seq. Replay all seq > since, in order, before live. Details and sample envelopes are in the API Contract.

## Planned tests and development workflow

~~~bash
# backend, after wrapper/test setup
./mvnw verify
# frontend, after scripts exist
npm run lint
npm test
npm run build
# load test, after script is created
k6 run tests/load/websocket.js
~~~

Use real PostgreSQL/Redis in integration tests. Record commit SHA, test environment, expected/actual, pass/fail and time. Do not claim 50-client performance before running the live test. See testing plan for reconnect, concurrency, AI outage and accessibility tests.

## Deployment and walkthrough

Suggested first option: always-on Railway Hobby, subject to actual usage, quota and budget; AWS Lightsail or paid Render alternative. Persistent PostgreSQL, shared Redis, private secrets, HTTPS/WSS and tested restart are required. For G1 run two backend gateways with one fenced active simulator. Monitor cadence, replay gaps, latency and AI backlog/spend through 31 January.

The walkthrough will explain:
1. Subscribe-before-watermark replay and sequence deduplication.
2. Transactional over locks, uniqueness and idempotent settlement.
3. Intent classification plus whitelisted SQL-backed stats, AI validation, and no invented numbers.
4. 100,000 fan scaling bottlenecks and real 50-client measurements.

## Engineering documents

- [Product Requirements Document](docs/01_Product_Requirements_Document.docx)
- [Software Requirements Specification](docs/02_Software_Requirements_Specification.docx)
- [High-Level Design](docs/03_High_Level_Design.docx)
- [Low-Level Design](docs/04_Low_Level_Design.docx)
- [Database Design and ER Diagram](docs/05_Database_Design_and_ER_Diagram.docx)
- [API Contract Specification](docs/06_API_Contract_Specification.docx)
- [Security and AI Guardrails](docs/07_Security_and_AI_Guardrails_Specification.docx)
- [Testing and Deployment Plan](docs/08_Testing_and_Deployment_Plan.docx)
- [Architecture](ARCHITECTURE.md)

## License and attribution

Original application design and fictional sample data. No third-party sports assets or licenses assumed. Choose the repository license before public release; document dependencies and authorized assets. AI tooling may assist development, but the solo developer owns decisions, review, tests and walkthrough.

# Krikbuzz Live — Architecture

**Design baseline v1.0, 22 December 2026.** Owner: Roshanlal Maddheshiya. Architecture is proposed; verify all behavior against implementation, actual tests and deployed environment.

## Goals and constraints

- Mandatory contract: raw WebSocket /ws?matchId=demo&since=<seq> and JSON type "ball" with increasing sequence; persist and replay all after cursor.
- One demo delivery every <=3 seconds, looping fictional T20 cycles forever while healthy. Preserve match id demo and sequence across restart/cycle.
- 50 clients each receive each live ball in <=1 second under evaluator test; no LLM use on critical score path.
- Secure auth/roles, transactional predictions, chat moderation and grounded AI.
- Live service through 31 January 2027, not laptop dependent; public repo created after 21 December 12 AM.
- Solo Build timeline prioritizes mandatory functionality; G1/G2 and bonuses gated by evidence.

## Context

![System context](diagrams/system_context.png)

~~~mermaid
flowchart TD
    Fan[Fan / Admin browser PWA] -->|HTTPS/WSS| Edge[TLS edge]
    Edge --> App[Spring Boot REST + WS + domain]
    App -->|Transaction and replay| PG[(PostgreSQL)]
    App <-->|Realtime fan-out and rate limit| Redis[(Redis)]
    App -->|Async commentary / typed intent / moderation| LLM[Gemini / Groq]
    App --> Push[Web Push]
~~~

Start with a Java 21 / Spring Boot 4.2.1 modular monolith. Spring AI 2.1.1 is the researched compatibility baseline. React TypeScript SPA consumes HTTP and native browser WebSocket. Spring Data JPA plus Flyway owns schema; Redis Pub/Sub is ephemeral notification infrastructure. PostgreSQL is authoritative and recoverable.

## Module boundaries

| Module | Owns |
|---|---|
| auth/user | Safe DTOs, BCrypt, JWT signed + expiry/issuer/audience, FAN and ADMIN |
| match/scoring | Immutable delivery events, deterministic score reducer, scorecard, player and innings state |
| simulator | Schedule and single fenced producer, due slot, fictional scenarios, manual ADMIN advance |
| realtime | Native TextWebSocketHandler, per-match ordered replay, single session writer, queue bounds |
| prediction | Per-over lock; unique user/over; 10/3/0 settlement ledger; cycle rank |
| chat | Sliding 5/10s user/match limit, AI moderation, safe messages, broadcast |
| ai | Provider adapter, durable jobs, commentary/summary, typed intent and verified StatService |
| notifications | Consent/subscriptions, wicket events, dedupe, retries |
| common/persistence | Transactions, repositories, outbox relay, DTO error mapping, metrics |

Dependencies flow from controllers/handlers to application services to domain and repositories/interface adapters. No direct SQL or external model from frontend. A scoring reducer is deterministic and independent of WebSocket or AI.

## Ball ingestion and read models

![Event pipeline](diagrams/ball_pipeline.png)

1. Scheduler attempts a due tick every <=3s. Database lease + fencing/due slot prevents competing producers; ADMIN simulation uses the same engine and serialization.
2. Lock match then over row (consistent lock order), derive next seq from persisted last_seq, lock over on first delivery including wide/no-ball.
3. Pure reducer applies supported legal delivery, extras, strike, player stats and wickets. Legal over count uses six legal balls. At 120 legal balls, 10 wickets or chase target, finish innings. Void any unfinished over predictions. New cycle keeps last_seq monotonic.
4. Same transaction stores ball/score-after, current state, outbox and AI job; settle completed over/ledger idempotently; commit. Never call provider or send HTTP/WSS while locked.
5. Ordered outbox relay publishes event. If process dies after publish and before marking sent, duplicates are safe via event id/seq. PostgreSQL history is durable; Redis Pub/Sub may miss events.
6. Asynchronous commentary job uses exact persisted facts, validates output, stores provenance, and emits a separate commentary event. Ball delivery never waits.
7. Client only applies next contiguous seq; all score effects exactly once from deduped transport. Other events carry eventId + optional ballSeq; do not advance ball cursor.

## Replay and slow consumers

~~~mermaid
sequenceDiagram
    participant C as Browser (lastAppliedSeq 102)
    participant W as MatchWsHandler
    participant P as PostgreSQL
    C->>W: connect /ws?matchId=demo&since=102
    W->>W: Register REPLAY buffer
    W->>P: Read committed high-water H
    P-->>W: H = 105
    W->>P: Read 103..105 ordered batches
    W-->>C: seq 103, 104, 105
    W->>W: Merge buffered 106+, fill gaps, dedupe
    W-->>C: seq 106
    W->>W: Atomic LIVE transition
    W-->>C: seq 107...
~~~

A gateway subscribes/buffers before watermark, reads and serially sends missing events, drains buffered ordered events, and atomically transitions live under a session lock. Detect a gap and query DB missing range before continuing. If buffer limit exceeded, close and let fan reconnect from last applied seq. Heartbeats remove dead sessions. Periodically reconcile DB high-water per active match, not per fan, for missed Redis pub/sub notifications. Snapshot and cursor must be persisted together in IndexedDB PWA, never cursor alone; label offline score stale.

## Persistence and transactions

![ER diagram](diagrams/er.png)

Core hierarchy: matches -> match_cycles -> innings -> overs -> balls. users -> predictions/chat/push; teams -> players; ball -> commentary; innings -> summary. Additional operational outbox_events, ai_jobs, ai_cache, simulator_lease, point ledger and player statistics.
- UNIQUE(match_id,seq) and UNIQUE(user_id,over_id); UNIQUE(prediction_id) on ledger.
- Over states OPEN, LOCKED, RESOLVED, VOID; prediction PENDING, RESOLVED, VOID. Lock match then same over row for both prediction and delivery. First delivery closes prediction, even wide. Correct =10, adjacent=3, incorrect=0; incomplete over VOID. Leaderboard is current cycle, deterministic ties.
- Index ball history match/seq; chat match/time; ranking cycle/user; job/outbox status and due time. Query large replay in batches internally, no silent API truncation.
- Flyway additive migration + DB constraints, no Hibernate production auto-update/drop. Backups and restore checks preserve highest seq.

## AI and security

![Grounded AI flow](diagrams/ai_grounding.png)

Ask: bounded question -> typed allowlisted intent and scope -> validated stats repository -> deterministic fact formatting -> answer/refusal. LLM does not execute arbitrary SQL, browse, access credentials or invent metrics. Answers are tied to a committed snapshot/asOfSeq. Commentary only persisted ball facts, no fabricated shot speed or external claim. Validate one line (<280 chars), cache only identical canonical facts + model/prompt version, mark provenance AI/CACHE/FALLBACK and retry if needed. At 28,800 deliveries/day, verify provider quotas and cost; do not pretend fallback is AI. Outage must not block scoring.

Chat: JWT, validate text, shared atomic Redis rolling-window attempt limit (5/10s), AI classifier APPROVE/BLOCK with schema; blocked abuse 422, limited 429, unavailable moderation 503. Persist only approved, publish after commit.

Server-only secrets, BCrypt hash, short-lived signed JWT, normalized unique email, signup always FAN, ADMIN seeded securely. Strict TLS/WSS/origins (allow nonbrowser evaluator client appropriately), safe DTOs, escaped output, no stack trace/secrets; bounded request and WS sizes. No sensitive user data in model prompt. Push opt-in; voice uses browser support with text fallback.

## Deployment, scaling and tradeoffs

![Target two-instance deployment](diagrams/deployment.png)

Initial single container backed by persistent PostgreSQL and Redis. G1 adds two gateways behind TLS load balancer, shared pub/sub and single active fenced producer. Prefer same origin reverse proxy. Use staging CI build/tests, smoke and live 50-client latency test, monitor until 31 Jan. Provider must be always-on; cost/credits not yet confirmed.

Estimate for 100,000 fans: one 1 KB event every 3s -> approximately 33.3 MB/s payload before TLS, chat, comments and replay. Connection memory/network, slow consumers, chat bursts and concurrent predictions become likely bottlenecks. Scale gateway shards; cache current read model; bounded backpressure/disconnect+replay; isolate chat and AI, aggregate rankings; add DB partitions or replicas only when measured. No 100k load claim.

| Decision | Reason |
|---|---|
| Modular monolith before microservices | Solo delivery, testing simplicity, explicit module boundaries |
| PostgreSQL before Redis-only history | Durable ordered replay and transactional integrity |
| Native WebSocket before STOMP | Exact protocol expected by evaluator |
| Transactional outbox | Prevent dual-write loss; handle duplicates |
| Redis Pub/Sub + reconciliation | Low-latency fan-out; at-most-once notifications are not durable |
| Async provider + verified SQL facts | Dependable score path, cost control and factual AI |
| PWA snapshot + cursor | Resilient offline view, clear stale status |

## Operational and testing gates

- Health exact /api/health; protect internal Actuator endpoints.
- Metrics: commit cadence, WebSocket lag p50/p95/p99/max, active connections, queue depth/reconnect, gaps, Redis health, DB time, AI failures/cache/fallback and spend.
- Fresh DB, migration upgrade, restore separate DB, crash after commit, invalid roles/keys, locks, 5/10s, AI injection/timeout, per-ball commentary, summary, mobile/keyboard and offline tests.
- Live 50-client test: count every expected seq for each client; measure commit-to-receipt; record max <=1s or fail, replay after induced loss, no duplicate score effects.
- Two-instance test: connect to each separately, prove same delivery and no duplicates after restart; otherwise G1 not earned.

## References

- [Spring native WebSocket](https://docs.spring.io/spring-framework/reference/web/websocket/server.html)
- [Spring AI 2.1.1 and Boot compatibility](https://spring.io/blog/2026/12/18/spring-ai-2-1-1-and-2-0-4-available-now/)
- [Redis Pub/Sub delivery](https://redis.io/docs/latest/develop/pubsub/)
- [PostgreSQL row locks](https://www.postgresql.org/docs/current/explicit-locking.html)
- [AWS transactional outbox](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html)
- [ICC Law 17 over validity](https://www.icc-cricket.com/news/mens-odi-match-clause-17-the-over)

Open decisions: GitHub repository location/state, hosting and AI quota/cost, final evaluator interpretations for unspecified payloads, live deployment and benchmark results. Verify before submission.

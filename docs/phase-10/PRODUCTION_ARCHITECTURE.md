# Production Architecture — Krikbuzz Live (Phase 10)

## 1. Purpose (What & Why)
Defines the cloud deployment topology, network boundaries, and runtime data flows across **Vercel Hobby**, **Railway Free**, **Aiven Free PostgreSQL**, **Aiven Free Valkey**, and **Groq API** so that every stateful, real-time, and security invariant from Phases 1–9 holds in production.

## 2. Deployment Architecture

```mermaid
flowchart TB
    Fan["Fan Browser / Mobile PWA"] -->|HTTPS Static SPA| Vercel["Vercel Hobby (frontend/dist)"]
    Fan -->|HTTPS REST /api/*| Railway["Railway Free (Java 21 Spring Boot)"]
    Fan -->|WSS /ws?matchId=demo&since=seq| Railway
    Railway -->|JDBC + TLS verify-ca| AivenPG["Aiven Free PostgreSQL 16"]
    Railway -->|rediss:// + TLS| AivenVK["Aiven Free Valkey"]
    Railway -->|HTTPS + Bearer Key| Groq["Groq API (openai/gpt-oss-20b)"]
```

## 3. Network Architecture & Trust Boundaries

```mermaid
flowchart LR
    Internet["Public Internet"] -->|TLS 1.3 HTTPS / WSS| Edge["Railway & Vercel TLS Edge"]
    Edge -->|Validated ALLOWED_ORIGIN & JWT| App["Spring Boot Container (:PORT)"]
    App -->|Private TLS + CA Cert| PG["Aiven PostgreSQL (SSL Required)"]
    App -->|Private TLS + Password| VK["Aiven Valkey (SSL Required)"]
    App -->|Outbound HTTPS| AI["Groq API"]
```

- **Publicly Exposed:** Only Vercel (`HTTPS`) and Railway (`HTTPS` + `WSS`).
- **Private / Credentialed:** Aiven PostgreSQL and Aiven Valkey require TLS + credentials injected via Railway environment variables.

## 4. REST API & Transactional Flow

```mermaid
sequenceDiagram
    participant C as Fan Client
    participant R as Railway Spring Boot
    participant V as Aiven Valkey
    participant P as Aiven PostgreSQL
    participant G as Groq API

    C->>R: POST /api/matches/demo/chat (JWT)
    R->>V: Atomic Lua sliding-window check (5/10s)
    alt Rate limit exceeded
        R-->>C: HTTP 429 Retry-After
    else Allowed
        R->>G: Moderate message (timeout 5s)
        alt Abusive
            R-->>C: HTTP 422 Unprocessable Entity
        else Approved
            R->>P: TX: Insert chat_messages + outbox_events
            R-->>C: HTTP 201 Created
        end
    end
```

## 5. WebSocket Connection, Replay & Live Fan-Out

```mermaid
sequenceDiagram
    participant C as Client
    participant H as MatchWebSocketHandler
    participant P as Aiven PostgreSQL
    participant V as Aiven Valkey Pub/Sub

    C->>H: WSS /ws?matchId=demo&since=S
    H->>H: Validate Origin & matchId -> Register REPLAY
    H->>P: Read watermark H & balls (S < seq <= H)
    H-->>C: Send replayed balls serially
    H->>H: Merge buffered live events & deduplicate seq
    H->>H: Transition REPLAY -> LIVE
    V-->>H: OutboxRelay publishes new balls via Valkey
    H-->>C: Deliver live ball (< 1s)
```

## 6. Database & Cache Connections

```mermaid
flowchart LR
    SB["Spring Boot"] -->|HikariCP (max 8 conns, TLS)| PG[(Aiven PostgreSQL)]
    SB -->|Lettuce Pool (rediss:// TLS)| VK[(Aiven Valkey)]
    PG -->|Authoritative History| Replay["Balls, Scorecards, Predictions, Chat"]
    VK -->|Ephemeral Distribution| Live["Pub/Sub Fan-out + Lua Rate Limiter"]
```

## 7. AI Commentary Pipeline

```mermaid
flowchart LR
    Sim["Simulator / ADMIN"] -->|TX Commit| Jobs["ai_jobs (READY)"]
    Worker["CommentaryWorker (Bounded Pool)"] -->|Claim Lease| Jobs
    Worker -->|BallFacts Only| Groq["Groq openai/gpt-oss-20b"]
    Groq -->|Valid JSON| Val["CommentaryValidator"]
    Val -->|Verified| DB["Persist commentary (AI) + Outbox"]
    Groq -->|HTTP 429 / Timeout| FB["Persist labeled FALLBACK + Retry Backoff"]
```

## 8. CI/CD Workflow

```mermaid
flowchart LR
    Dev["Developer Push / PR"] -->|GitHub| CI["GitHub Actions (.github/workflows/ci.yml)"]
    CI --> BE["Maven clean verify (Unit + Testcontainers)"]
    CI --> FE["ESLint + Vitest + Vite Build"]
    CI --> IMG["Docker Image Build Check"]
    BE & FE & IMG -->|Manual / Approved Merge to main| Rel["Railway & Vercel Deploy"]
```

## 9. Responsibility, Limitations & Acceptance Criteria
- **Responsibility:** Developer approves Railway/Vercel/Aiven links; Engineering Assistant maintains Spring Boot & frontend integration.
- **Limitations:** Single Railway instance (`512 MB` RAM), Aiven Free connection/storage caps, Groq 100 RPD on `openai/gpt-oss-20b`.
- **Acceptance Criteria:** All 7 flows verified end-to-end on deployed URLs with TLS and zero local-only dependencies.

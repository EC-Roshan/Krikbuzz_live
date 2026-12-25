# Phase 10 Deployment Plan — Krikbuzz Live

## 1. Objective & Scope (What & Why)
Deploy **Krikbuzz Live** at **₹0 personal expenditure** (no AWS, no Azure, no credit card) using:
- **Frontend:** Vercel Hobby (`frontend/`, React + TypeScript + Vite static build)
- **Backend:** Railway Free (Java 21 Spring Boot `backend/Dockerfile`, dynamic `$PORT`)
- **PostgreSQL:** Aiven Free PostgreSQL (TLS-validated)
- **Cache / Pub-Sub:** Aiven Free Valkey (`rediss://` TLS, Redis-compatible)
- **AI Provider:** Groq API (`openai/gpt-oss-20b`, server-side only)

Required availability: **through 31 January 2027** (submission deadline: **27 December 2026, 11:59 PM IST**).

## 2. Implementation Steps (How)
1. **Provision Aiven Free PostgreSQL & Valkey:** Obtain host, port, credentials, and Aiven CA certificate (`ca.pem` / `sslrootcert`).
2. **Configure `application-prod.yml`:** Add HikariCP pool caps (`maximum-pool-size: 8`), Aiven PostgreSQL TLS (`sslmode=verify-ca`), Valkey TLS (`rediss://`), and JVM memory flags (`-XX:MaxRAMPercentage=70.0 -XX:+UseG1GC`).
3. **Deploy Backend to Railway Free:** Connect GitHub repo (`backend/`), inject all secrets in Railway Variables, verify `/api/health` and Flyway V1–V6.
4. **Deploy Frontend to Vercel Hobby:** Set Root Directory `frontend`, `npm ci`, `npm run build`, output `dist`, and set `VITE_API_BASE_URL` + `VITE_WS_BASE_URL` to Railway's `https://` / `wss://` URL.
5. **Canonical URL Strategy (Option A vs Option B):**
   - **Option A (Vercel UI -> Railway API/WSS):** Vercel serves `frontend/dist` and calls `VITE_API_BASE_URL` (`https://<railway>`) and `VITE_WS_BASE_URL` (`wss://<railway>`) directly. Works for browser users, but Vercel rewrites do **not** proxy `/ws` if an automated evaluator probes `wss://<vercel-url>/ws`.
   - **Option B (Recommended Canonical URL on Railway + Vercel Mirror):** Serve `frontend/dist` from Spring Boot static resources on Railway (with SPA fallback excluding `/api/**` and `/ws/**`) so **one canonical Railway HTTPS URL** satisfies UI + `/api/*` + `/ws` on the exact same origin, while keeping Vercel live as the dedicated frontend mirror.
6. **Execute Production Verification:** Run API contract, 50-client `k6` WSS load test, chat/AI/prediction checks, and 60-minute soak test.

## 3. Roles & Dependencies
- **Developer (Roshanlal Maddheshiya):** Creates Aiven, Railway, and Vercel accounts/projects, enters secrets in dashboards, approves GitHub pushes and final submission.
- **Engineering Assistant:** Audits code, writes `application-prod.yml` and CI/CD updates, runs non-destructive verification and load tests.
- **Dependencies:** Aiven Free tier availability, Railway Free credit quota, Groq API quota, GitHub repository (`EC-Roshan/Krikbuzz_live`).

## 4. Resource Limitations, Risks & Mitigations
| Risk / Limitation | Impact | Mitigation / Action |
| :--- | :--- | :--- |
| **Aiven Free PostgreSQL storage (~1 GB–5 GB)** vs ~1.09M balls (~3.5–4.5 GB) | Storage exhaustion before Jan 31 | Measure exact Aiven free disk quota; never silently delete `balls`; archive/prune only *processed* `outbox_events` / `ai_jobs` if approved, or adjust simulator cadence after verification |
| **Railway Free $5 trial / 512 MB RAM** | Credit exhaustion or OOM kill | Cap JVM heap (`-Xmx256m` / `MaxRAMPercentage=65%`), HikariCP `8` connections, measure RSS in 60m soak test; report credit burn rate honestly |
| **Groq `openai/gpt-oss-20b` 100 RPD free limit** | 28,800 balls/day exhausts quota in minutes | Keep `FALLBACK` commentary labeled honestly; prioritize Chat Moderation & Ask the Match; document batching or Cloudflare Workers AI Free |
| **Vercel WS proxy limitation** | `/ws` fails if routed through Vercel rewrites | Point frontend directly to `wss://<railway-domain>/ws`, or serve static SPA on Railway as canonical URL |

## 5. Acceptance Criteria
- Public HTTPS frontend URL and `wss://<backend>/ws` verified live.
- All M1–M7 endpoints pass against production.
- 50-client `k6` WSS test passes (`0` missing/duplicate `seq`, live lag `< 1s`).
- Zero OOM restarts during soak test; zero secrets in Git or frontend bundles.

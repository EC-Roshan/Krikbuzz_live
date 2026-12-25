# Security Plan — Phase 10 Production Deployment

## 1. Purpose (What & Why)
Ensures **Krikbuzz Live** meets production security standards across authentication, transport encryption, origin validation, secrets management, and AI prompt safety with zero exposed credentials.

## 2. Controls & Implementation (How)
| Area | Control | Implementation |
| :--- | :--- | :--- |
| **Password Storage** | BCrypt hashing | `BCryptPasswordEncoder` in `AuthService` & `AdminBootstrapRunner`; plaintext never logged or persisted |
| **JWT Signing** | HS256 (`>= 256-bit` secret) | Injected via Railway `JWT_SECRET` env var; stateless `JwtAuthenticationFilter` |
| **RBAC** | Server-side `FAN` / `ADMIN` | Signup forces `FAN`; `POST /api/matches/:id/simulate` requires `ADMIN` (`401`/`403` enforced) |
| **Admin Bootstrap** | Unique strong credentials | Rotated 24-char `ADMIN_PASSWORD`; never use placeholder values in production |
| **CORS & WS Origins** | Explicit origin allowlist | `ALLOWED_ORIGIN` set to exact Vercel + Railway HTTPS origins; enforced by `SecurityConfig` & `MatchHandshakeInterceptor` |
| **Database TLS** | Certificate-validated TLS | Aiven `sslmode=verify-ca` with Aiven CA certificate (`sslrootcert`) |
| **Valkey TLS** | Encrypted `rediss://` | `rediss://default:<password>@<host>:<port>` with TLS enabled |
| **AI Guardrails** | Untrusted input & fail-closed | Moderation rejects `422` and fails closed `503`; Ask uses intent whitelist + DB `StatsService` only |
| **Secrets Hygiene** | Zero repo/bundle leakage | `.env*` gitignored; `.dockerignore` blocks `.env*`; frontend uses only `VITE_API_BASE_URL` & `VITE_WS_BASE_URL` |

## 3. Risks & Mitigations
- **Stale Admin Password on Redeploy:** `AdminBootstrapRunner` only creates `ADMIN_EMAIL` if absent. Rotating an existing admin password requires updating `users.password_hash` in PostgreSQL.
- **Overly Broad CORS:** Never set `ALLOWED_ORIGIN=*` in production; list only exact `https://` origins.

## 4. Responsibility, Dependencies & Acceptance Criteria
- **Responsibility:** Developer provisions secrets in Railway/Vercel dashboards; Engineering Assistant verifies Spring Security, TLS, and log hygiene.
- **Acceptance Criteria:** `401`/`403` verified on protected/admin endpoints, TLS active on HTTPS/WSS/PG/Valkey, zero secrets in Git history or frontend `dist/`.

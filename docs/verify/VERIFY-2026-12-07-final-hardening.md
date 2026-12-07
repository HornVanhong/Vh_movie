# Final Hardening & Verification Report

> **Date:** 2026-12-07
> **Requirement IDs:** NFR-001, NFR-002, NFR-003, NFR-004, NFR-005 (`TC-004`)
> **SPECs:** SPEC-001 through SPEC-005
> **Verifier:** AI developer / security reviewer
> **Result:** Pass (`TC-004` live Next.js + Spring Boot + PostgreSQL 16 E2E and full test/guard suites pass; `NFR-001`, `NFR-003`, `NFR-005` promoted to `Verified`; `NFR-004` kept `Approved` pending manual checklist sign-off)

## 1. Security & Architecture Hardening Finding Resolved

- **Build-Time Rewrite Baking Fix (`frontend/next.config.ts` → `frontend/src/app/api/v1/[...path]/route.ts`):**
  - During `next build`, static `rewrites()` in `next.config.ts` baked `BACKEND_INTERNAL_URL` into `.next/routes-manifest.json`, preventing runtime changes to `BACKEND_INTERNAL_URL` without rebuilding Docker images and risking header/Origin mismatches across `localhost` vs `127.0.0.1` or multi-cookie collapsing.
  - Replaced with a Node.js App Router Route Handler (`export const dynamic = "force-dynamic"`) that:
    - Resolves `process.env.BACKEND_INTERNAL_URL` dynamically at request time.
    - Rejects `.` / `..` / backslash path segments (`400 INVALID_PATH`) and validates `targetUrl.origin === baseUrl.origin` (SSRF guard).
    - Forwards safe request headers (`cookie`, `x-csrf-token`, `x-xsrf-token`, `content-type`, `accept`, `x-forwarded-*`) and omits mismatched browser `Origin` headers for BFF proxy requests while leaving Spring Boot CSRF and direct-origin CORS enforcement intact.
    - Preserves multiple `Set-Cookie` headers individually using `upstreamResponse.headers.getSetCookie()`.
    - Returns structured JSON `502 UPSTREAM_UNAVAILABLE` if the upstream Spring Boot process is unreachable.

## 2. Live Proxy E2E Execution (`TC-004`)

Executed `frontend/tests/e2e-live/proxy-live.spec.ts` (zero network mocks) against:
- Live PostgreSQL `16-alpine` container (`Flyway V1`–`V4` applied)
- Live Spring Boot executable JAR (`backend/target/movie-website-api-0.1.0-SNAPSHOT.jar`, `COOKIE_SECURE=false`) + local TMDB HTTP stub
- Standalone Next.js server (`node .next/standalone/server.js`, `BACKEND_INTERNAL_URL=http://127.0.0.1:18080`)

Verified end-to-end in Chromium:
- `GET /api/v1/health` returned `200` `{ status: "UP", ... }` through Next.js proxy.
- User registration (`/register`) and login (`/login`) returned three intact `Set-Cookie` headers: `access_token` (`HttpOnly`, `SameSite=Lax`, `Path=/api/v1`), `refresh_token` (`HttpOnly`, `SameSite=Lax`, `Path=/api/v1/auth`), and `XSRF-TOKEN` (`HttpOnly=false`, `Path=/`).
- Browser reload on `/account` preserved session via forwarded `access_token` cookie.
- State-changing `POST /api/v1/users/me/watchlist` without `X-CSRF-TOKEN` header returned `403 Forbidden`.
- Full authenticated watchlist (`POST` -> `/watchlist` `GET` -> `DELETE`), movie review (`POST` -> `PATCH` -> `DELETE`), token refresh (`POST /api/v1/auth/refresh` rotating `refresh_token` cookie), and logout (`POST /api/v1/auth/logout` clearing cookies + `/account` redirect) all succeeded through the live Next.js proxy.

## 3. Audit Summary (Security, API Consistency, Error Handling, UX)

- **Credentials & Secrets:** `git ls-files ".env*"` lists only `.env.example`; `.gitignore` ignores `.env` and `.env.*`. `bundle-secrets.test.ts` confirms zero occurrences of `TMDB_API_KEY`, `TMDB_READ_ACCESS_TOKEN`, or `JWT_SECRET` in `frontend/src/` or built `.next/static/*.js`. `JwtService` refuses startup on blank, placeholder, or `<32`-byte secrets. `SensitiveLoggingTest` confirms zero credential/token log leakage.
- **API & Error Consistency:** All 20 implemented REST endpoints align with `docs/architecture/openapi.yaml`. `application.yml` disables stack traces and raw exception messages (`server.error.include-stacktrace: never`), and `GlobalExceptionHandler` maps validation, auth, CSRF (`403`), ownership (`403`), conflict (`409`), rate limit (`429`), not found (`404`), and TMDB failures (`502`/`503`) consistently.
- **Frontend UX:** Core routes (`/`, `/discover`, `/search`, `/movies/[id]`, `/login`, `/register`, `/watchlist`, `/account`) include loading skeletons, empty states, recoverable error/retry banners, inline confirmations for destructive review deletion, keyboard-focus styles, accessible roles/labels (`StarRatingInput`, `TrailerModal`, `WatchlistButton`), and TMDB attribution.

## 4. Verification Command Results

| Command | Result | Scope |
|---|---|---|
| `JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home ./backend/mvnw -o -f backend/pom.xml verify` | **Pass (`BUILD SUCCESS`)** | **Surefire:** `28/28` unit/security tests; **Failsafe (PostgreSQL 16.16 Testcontainers IT):** `10/10` (`AuthAndSessionIT` 3, `FlywayMigrationIT` 1, `ReviewControllerIT` 3, `WatchlistControllerIT` 3) |
| `cd frontend && npm run typecheck && npm run lint && npm run build` | **Pass** | `0` TS/ESLint errors; `next build` built all routes including `ƒ /api/v1/[...path]` |
| `cd frontend && npm run test` | **Pass** | Vitest `13/13` files, `26/26` tests (includes `proxy-route.test.ts`) |
| `cd frontend && npm run test:e2e` | **Pass** | Playwright Chromium `8/8` mocked E2E tests (`13.4s`) |
| Live `TC-004` (`proxy-live.spec.ts` vs standalone Next.js + Spring Boot + PostgreSQL 16) | **Pass** | `1/1` live full-stack E2E (`5.0s`) |
| `python3 -m unittest discover -s .claude/hooks -p "test_*.py" && python3 .claude/hooks/trace_check.py` | **Pass** | `19` guard unit tests OK; `[guard:trace_check] OK` |

## 5. Requirement Status & Recommendations

- **Verified NFRs:**
  - `NFR-001` (`TC-001`, `TC-004`, `TC-005`, `TC-008`, `TC-021`, `TC-024`, `TC-028`, `TC-030`, `TC-032` all Pass) -> **`Verified`**
  - `NFR-002` (`TC-031`, `TC-036`, `TC-037`, `TC-038`, `TC-045` all Pass) -> **`Verified`**
  - `NFR-003` (`TC-001`, `TC-003`, `TC-018`, `TC-019`, `TC-020` all Pass) -> **`Verified`**
  - `NFR-005` (`TC-002`, `TC-009`, `TC-021`, `TC-034`, `TC-041` + all `FR-001`–`FR-015` verified) -> **`Verified`**
- **Remaining `Approved` NFR:**
  - `NFR-004` stays **`Approved`** (not `Verified`) because while automated Playwright checks cover mobile/desktop viewports (`375px`/`768px`/`1280px`) and key keyboard modals/controls, the Section 4 Manual Test Checklist in `docs/tests/TEST-PLAN.md` (manual accessibility + TMDB attribution audit across all 8 routes) remains unchecked for human owner sign-off.
- **Recommendations (for Owner Consideration Before Deployment Phase):**
  1. Complete the brief Section 4 Manual Test Checklist in `docs/tests/TEST-PLAN.md` across all 8 routes (especially keyboard navigation on `WatchlistButton`, `StarRatingInput`, and `/watchlist` mobile layout) to promote `NFR-004` to `Verified`.
  2. Notice `next.config.ts` uses `output: "standalone"` (matching `frontend/Dockerfile`), so production/local standalone runs should start `node .next/standalone/server.js` (or update `playwright.config.ts` `webServer.command` if you want to remove the `next start` standalone warning).
  3. In production (`COOKIE_SECURE=true`), verify `COOKIE_SECURE=true`, strong `JWT_SECRET` (>=32 chars), real `TMDB_API_KEY`, `OPENAPI_UI_ENABLED=false` (recommended for production hardening), and Postgres port overrides if co-located with another PostgreSQL daemon.

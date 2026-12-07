# Verification Report

> **Date:** 2026-12-07
> **Requirement IDs:** FR-004, FR-005, FR-006, FR-014, FR-015, NFR-001, NFR-002, NFR-005 (`TC-002`)
> **SPEC:** SPEC-001 (`TC-002`), SPEC-003 (Authentication & Cookie Session Security — Phase 7)
> **Verifier:** AI developer / tester
> **Result:** Pass (all backend unit/security, live PostgreSQL 16 Testcontainers ITs, frontend build/Vitest, and Playwright E2E checks pass; `NFR-001`–`NFR-005` and Phase 8 `FR-007`–`FR-011`/`FR-013` remain `Approved`)

## Scope

Phase 7 (`CHORE-006` / `SPEC-003`) + Docker / PostgreSQL 16 Testcontainers blocker resolution (`TC-002`, `AuthAndSessionIT`):
- **Docker Desktop & PostgreSQL 16 Testcontainers Fix:**
  - Started Docker Desktop (`Docker Engine 29.2.0`) and confirmed `postgres:16-alpine` availability.
  - Resolved `BadRequestException (Status 400)` from Testcontainers `1.21.0` / `docker-java 3.4.2` against Docker Engine `29.2.0` (which enforces minimum API version `1.44`) by adding `api.version=1.44` in `backend/src/test/resources/docker-java.properties`.
  - Note: Running `docker compose up -d postgres` directly on this host collided with an existing system PostgreSQL 18 daemon bound to host port `5432`; Testcontainers provisions dedicated `postgres:16-alpine` (`PostgreSQL 16.16`) instances on ephemeral host ports cleanly.
- **Live Database & Flyway Verification (`TC-002`, `AuthAndSessionIT`):**
  - `FlywayMigrationIT` (`TC-002`): Applied all 4 migrations (`V1`–`V4`) to an empty PostgreSQL `16.16` Testcontainer and verified Hibernate `ddl-auto=validate` and schema table presence (`users`, `refresh_tokens`, `watchlist_items`, `reviews`).
  - `AuthAndSessionIT` (`TC-021`–`TC-031`): Verified normalized lowercase registration (`USER` role, `$2...` BCrypt hash), duplicate `409 EMAIL_ALREADY_EXISTS`, `400 VALIDATION_ERROR`, generic `401 INVALID_CREDENTIALS`, per-IP+email `429 RATE_LIMIT_EXCEEDED`, `HttpOnly` `SameSite=Lax` cookies, SHA-256 refresh token persistence, CSRF `403` rejection without/with mismatched `X-CSRF-TOKEN`, `GET /api/v1/users/me` (`200` vs `401`), single-family refresh rotation (`family_id` preserved, old row revoked), token reuse detection committing full-family revocation in PostgreSQL (`@Transactional(noRollbackFor = InvalidCredentialsException.class)`), and logout revocation + cookie clearing (`204`).
- **Frontend Authentication UI:**
  - `AuthProvider` (`frontend/src/context/auth-context.tsx`), auth-aware `Navbar`, `/register`, `/login` (safe relative redirect sanitization), protected `/account` with logout race guard.

## Environment

- OS: macOS
- Docker: Docker Desktop (`Engine 29.2.0`, `postgres:16-alpine` running PostgreSQL `16.16`)
- Java: JDK `25.0.1` targeting Java `21` via Maven Wrapper (`./backend/mvnw -f backend/pom.xml verify`)
- Node.js `v24.16.0`, Playwright Chromium headless shell

## Commands executed and actual results

| Command | Result | Evidence |
|---------|--------|----------|
| `JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home ./backend/mvnw -f backend/pom.xml verify` | Pass | **Surefire (unit/security):** `Tests run: 22, Failures: 0, Errors: 0, Skipped: 0` (`MovieControllerWireMockTest` 9, `MovieServiceUnitTest` 3, `AuthControllerSecurityTest` 3, `SensitiveLoggingTest` 1, `HealthControllerTest` 3, `GlobalExceptionHandlerTest` 3). **Failsafe (PostgreSQL 16 Testcontainers IT):** `Tests run: 4, Failures: 0, Errors: 0, Skipped: 0` (`AuthAndSessionIT` 3, `FlywayMigrationIT` 1). `BUILD SUCCESS` in 44.931s |
| `cd frontend && npm run typecheck && npm run lint && npm run build` | Pass | `tsc --noEmit` exited 0; `next lint` passed (`No ESLint warnings or errors`); `next build` built all 9 routes cleanly |
| `cd frontend && npm run test` | Pass | Vitest: `Test Files 10 passed (10)`, `Tests 20 passed (20)` (includes `AuthFlow.test.tsx`, `safe-redirect.test.ts`, `bundle-secrets.test.ts`) |
| `cd frontend && SCREENSHOT_DIR=... npm run test:e2e` | Pass | Playwright: `6 passed (6.3s)` across `auth.spec.ts`, `shell.spec.ts`, `home-discovery.spec.ts`, and `search-discover-detail.spec.ts` |
| `python3 -m unittest discover -s .claude/hooks -p "test_*.py"` | Pass | Executed after final docs/traceability edit |
| `python3 .claude/hooks/trace_check.py` | Pass | Executed after final docs/traceability edit |

## Test cases

| TC ID | Result | Evidence / notes |
|-------|--------|-----------------|
| TC-002 | Pass | `FlywayMigrationIT.java` (1/1) applied Flyway `V1`–`V4` on live PostgreSQL `16.16` Testcontainer and verified Hibernate schema validation |
| TC-021 – TC-031 | Pass | Verified in both MockMvc security suite (`AuthControllerSecurityTest.java`, 3/3) and live PostgreSQL 16 Testcontainers (`AuthAndSessionIT.java`, 3/3) |
| TC-032 | Pass | `SensitiveLoggingTest.java` (1/1) verified raw passwords, `JWT_SECRET`, access tokens, and raw refresh tokens never appear in logs or `AppSecurityProperties.toString()` |
| TC-033 | Pass | `AuthFlow.test.tsx` (2/2) + `frontend/tests/e2e/auth.spec.ts` verified anonymous `/account` redirect, UI registration, login, reload persistence, and sign-out redirect |

## Visual Evidence

- Register (`/register`): `/Users/themacstore/.gemini/antigravity-cli/brain/467bd30b-0403-451d-b0b9-b816df7495ee/phase7-register.png`
- Login (`/login`): `/Users/themacstore/.gemini/antigravity-cli/brain/467bd30b-0403-451d-b0b9-b816df7495ee/phase7-login.png`
- Account (`/account`): `/Users/themacstore/.gemini/antigravity-cli/brain/467bd30b-0403-451d-b0b9-b816df7495ee/phase7-account.png`

## Requirement Status & Remaining Scope

- Promoted `FR-004`, `FR-005`, `FR-006`, `FR-014`, and `FR-015` to `Verified` in `docs/requirements/FRD.md` and `docs/traceability.md` based on passing live PostgreSQL 16, security, component, and E2E evidence (`TC-021`–`TC-033`).
- `NFR-001` (`TC-004` proxy E2E pending), `NFR-002`–`NFR-005` (shared with Phase 8), and `FR-007`–`FR-011`, `FR-013` remain `Approved` until Phase 8 (`CHORE-007` / `CHORE-008`) implementation and verification.

## Decision

Docker/PostgreSQL integration blockers (`TC-002` and `AuthAndSessionIT`) are resolved and passing against live PostgreSQL `16.16` Testcontainers. Phase 7 (`CHORE-006` / `SPEC-003`) is ready for final owner approval before starting Phase 8 (`CHORE-007` / `CHORE-008`).

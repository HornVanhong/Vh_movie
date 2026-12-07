# Verification Report

> **Date:** 2026-12-07
> **Requirement IDs:** FR-007, FR-008, FR-009, FR-010, FR-011, FR-013, NFR-002
> **SPECs:** SPEC-004 (`CHORE-007`), SPEC-005 (`CHORE-008`)
> **Verifier:** AI developer / tester
> **Result:** Pass (all backend unit/security, live PostgreSQL 16 Testcontainers ITs, frontend build/Vitest, and Playwright E2E checks pass; `NFR-001`, `NFR-003`, `NFR-004`, `NFR-005` remain `Approved` pending full NFR/proxy/manual checklist review)

## Scope

Phase 8 (`CHORE-007` Watchlist / `SPEC-004` & `CHORE-008` Reviews / `SPEC-005`):
- **Watchlist (`CHORE-007` / `SPEC-004`):**
  - `WatchlistItemEntity`, `WatchlistRepository`, `WatchlistService`, `WatchlistController` (`GET /api/v1/users/me/watchlist`, `POST /api/v1/users/me/watchlist`, `GET /api/v1/users/me/watchlist/{tmdbMovieId}/status`, `DELETE /api/v1/users/me/watchlist/{tmdbMovieId}`).
  - Principal-only ownership checks (forged `userId` ignored), duplicate prevention (`409 WATCHLIST_ALREADY_EXISTS`), minimal TMDB display snapshot (`movie_title`, `poster_path`, `release_year`), `404` on absent movie/item, and `401`/`403` security boundaries.
  - Frontend `WatchlistButton` on `/movies/[id]` (anonymous login redirect + authenticated status toggle) and protected `/watchlist` page with loading skeletons, empty state, error retry, remove actions, and pagination.
- **Movie Reviews (`CHORE-008` / `SPEC-005`):**
  - `ReviewEntity`, `ReviewRepository` (SQL `COUNT`/`AVG` summary + newest-first paginated `JOIN FETCH`), `ReviewService`, `ReviewController` (`GET /api/v1/movies/{tmdbMovieId}/reviews`, `POST /api/v1/movies/{tmdbMovieId}/reviews`, `PATCH /api/v1/reviews/{reviewId}`, `DELETE /api/v1/reviews/{reviewId}`).
  - Strict 1–5 star rating validation, `<= 2000` char trim/blank-to-null normalization, one review per user per movie (`409 REVIEW_ALREADY_EXISTS`), email/credential exclusion in `ReviewDto`, `isOwner` derivation, and owner-only `PATCH`/`DELETE` (`403 FORBIDDEN` for non-owners).
  - Frontend accessible `StarRatingInput` (`role="radiogroup"`) and `MovieReviewsSection` on `/movies/[id]` supporting guest public view + login CTA, create validation + char counter, inline edit (`(Edited)` indicator), inline delete confirmation, and pagination.

## Environment

- OS: macOS
- Docker: Docker Desktop (`Engine 29.2.0`, PostgreSQL `16.16` via `postgres:16-alpine` Testcontainers)
- Java: JDK `25.0.1` targeting Java `21` via Maven Wrapper (`./backend/mvnw -o -f backend/pom.xml verify`)
- Node.js `v24.16.0`, Playwright Chromium headless shell

## Commands executed and actual results

| Command | Result | Evidence |
|---------|--------|----------|
| `JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home ./backend/mvnw -o -f backend/pom.xml verify` | Pass | **Surefire (unit/security):** `Tests run: 28, Failures: 0, Errors: 0, Skipped: 0` (`MovieControllerWireMockTest` 9, `MovieServiceUnitTest` 3, `AuthControllerSecurityTest` 3, `SensitiveLoggingTest` 1, `HealthControllerTest` 3, `GlobalExceptionHandlerTest` 3, `ReviewServiceUnitTest` 3, `WatchlistServiceUnitTest` 3). **Failsafe (PostgreSQL 16.16 Testcontainers IT):** `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0` (`AuthAndSessionIT` 3, `FlywayMigrationIT` 1, `ReviewControllerIT` 3, `WatchlistControllerIT` 3). `BUILD SUCCESS` |
| `cd frontend && npm run typecheck && npm run lint && npm run build` | Pass | `tsc --noEmit` exited 0; `next lint` passed (`No ESLint warnings or errors`); `next build` built all 10 routes (`/`, `/account`, `/discover`, `/login`, `/movies/[id]`, `/register`, `/search`, `/watchlist`) |
| `cd frontend && npm run test` | Pass | Vitest: `Test Files 12 passed (12)`, `Tests 24 passed (24)` (includes `WatchlistFlow.test.tsx`, `MovieReviewsSection.test.tsx`, updated `MovieDetailClient.test.tsx`) |
| `cd frontend && SCREENSHOT_DIR=... npm run test:e2e` | Pass | Playwright: `8 passed (9.7s)` across all 8 E2E specs (`watchlist.spec.ts`, `reviews.spec.ts`, and existing suites) |
| `python3 -m unittest discover -s .claude/hooks -p "test_*.py"` | Pass | Executed after final documentation/traceability edits |
| `python3 .claude/hooks/trace_check.py` | Pass | Executed after final documentation/traceability edits |

## Test cases

| TC ID | Result | Evidence / notes |
|-------|--------|-----------------|
| TC-034 – TC-038 | Pass | `WatchlistServiceUnitTest.java` (3/3) + PostgreSQL 16 Testcontainers `WatchlistControllerIT.java` (3/3) verified creation, snapshot persistence, duplicate `409`, anonymous `401`, forged `userId` isolation, and owner-only `DELETE` (`204` vs `404`) |
| TC-039 | Pass | `WatchlistFlow.test.tsx` (2/2) + `frontend/tests/e2e/watchlist.spec.ts` verified anonymous `/watchlist` redirect, toggle on `/movies/550`, `/watchlist` display, and removal back to empty state |
| TC-040 – TC-045 | Pass | `ReviewServiceUnitTest.java` (3/3) + PostgreSQL 16 Testcontainers `ReviewControllerIT.java` (3/3) verified public aggregate & zero-email reads, `POST` validation/duplicate `409`/CSRF `403`, owner `PATCH` & `DELETE`, and non-owner `403` protection |
| TC-046 | Pass | `MovieReviewsSection.test.tsx` (2/2) + `frontend/tests/e2e/reviews.spec.ts` verified guest read-only view and signed-in create, edit, and delete flows on `/movies/550` |

## Visual Evidence

- Watchlist (`/watchlist`): `/Users/themacstore/.gemini/antigravity-cli/brain/467bd30b-0403-451d-b0b9-b816df7495ee/phase8-watchlist.png`
- Movie Detail Community Reviews (`/movies/550`): `/Users/themacstore/.gemini/antigravity-cli/brain/467bd30b-0403-451d-b0b9-b816df7495ee/phase8-reviews.png`

## Requirement Status & Remaining Scope

- Promoted `FR-007`, `FR-008`, `FR-009` (committed in `5b5c8ae`), and `FR-010`, `FR-011`, `FR-013`, `NFR-002` to `Verified` in `docs/requirements/FRD.md` and `docs/traceability.md`.
- Kept `NFR-001` (`TC-004` live proxy E2E `Not run`), `NFR-003`, `NFR-004` (manual viewport/accessibility checklist), and `NFR-005` as `Approved` pending final hardening / manual verification review.
- Host note: `docker-compose.yml` port `5432` still collides with the pre-existing macOS local PostgreSQL 18 daemon if started without overriding the host port; Testcontainers executes cleanly on ephemeral ports.

## Decision

Phase 8 (`CHORE-007` Watchlist & `CHORE-008` Reviews) completes `SPEC-004` and `SPEC-005` across backend, frontend, PostgreSQL 16 integration tests, Vitest, and Playwright E2E. Ready for owner review before any further phase.

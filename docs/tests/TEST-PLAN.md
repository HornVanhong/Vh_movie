# Test Plan

> **Last Updated:** 2026-12-07
> Concrete test cases (`TC-001`–`TC-046`) created for `SPEC-001` through `SPEC-005` covering `FR-001`–`FR-015` and `NFR-001`–`NFR-005`. `TC-047`–`TC-053` added as `NFR-004` regression tests for owner-authorized `BUG-001`–`BUG-007`.

## 1. Strategy

| Level | Tool / framework | Command | Runs in CI |
|-------|------------------|---------|-----------|
| Backend unit | JUnit 5 + Mockito | `./backend/mvnw -f backend/pom.xml test` (verified) | yes |
| Backend integration | Spring Boot Test + Testcontainers (PostgreSQL 16) + WireMock | `./backend/mvnw -f backend/pom.xml verify` (requires Docker) | yes |
| Frontend unit/component | Vitest + React Testing Library | `cd frontend && npm run test` (verified) | yes |
| End-to-end | Playwright | `cd frontend && npm run test:e2e` (verified on Chromium) | yes |
| API contract | OpenAPI 3.0 validation (`openapi.yaml`) + MockMvc/RestAssured assertions | `./backend/mvnw -f backend/pom.xml test` | yes |
| Guards | Python unit tests + traceability check | `python3 .claude/hooks/trace_check.py` (verified) | yes |
| Manual | Browser, responsive, keyboard, and TMDB compliance checklist | checklist below | no |

## 2. Test Cases

| TC ID | Verifies (FR/NFR) | SPEC | Type | Steps / scenario | Expected | Automated at | Status |
|-------|-------------------|------|------|------------------|----------|--------------|--------|
| TC-001 | NFR-001, NFR-003 | SPEC-001 | integration | Call `GET /api/v1/health` | Returns `200 OK` with `{ status: "UP" }` and zero internal secrets or stack traces | `backend/src/test/java/com/moviewebsite/api/common/HealthControllerTest.java` | Pass |
| TC-002 | NFR-005 | SPEC-001 | integration | Boot Spring Boot context against empty PostgreSQL 16 Testcontainer with Flyway `V1`–`V4` and `ddl-auto=validate` | All migrations succeed and Hibernate schema validation passes | `backend/src/test/java/com/moviewebsite/api/common/FlywayMigrationIT.java` | Pass |
| TC-003 | NFR-003 | SPEC-001 | integration | Send malformed JSON and invalid DTO payload to `/api/v1/*` | Returns `400 Bad Request` structured `ErrorResponse` without stack trace | `backend/src/test/java/com/moviewebsite/api/common/GlobalExceptionHandlerTest.java` | Pass |
| TC-004 | NFR-001 | SPEC-001 | integration | Send browser request through Next.js `/api/v1/*` proxy including cookies and `X-CSRF-TOKEN` | Backend receives request & headers; `Set-Cookie` headers return intact | `frontend/tests/lib/proxy-route.test.ts` + `frontend/tests/e2e-live/proxy-live.spec.ts` | Pass |
| TC-005 | NFR-001 | SPEC-001 | unit | Build Next.js production bundle and scan `.next/static` output for `TMDB_` or `JWT_` strings | Zero matches found in browser-delivered assets | `frontend/tests/security/bundle-secrets.test.ts` | Pass |
| TC-006 | NFR-004 | SPEC-001 | e2e | Render core routes at `375px`, `768px`, and `1280px` and navigate controls using Tab/Enter/Escape | No horizontal overflow; all interactive controls reachable and focus-visible | `frontend/tests/e2e/shell.spec.ts` + `home-discovery.spec.ts` | Pass |
| TC-007 | NFR-004 | SPEC-001 | unit | Render `Footer` component | Displays TMDB attribution text and logo without claiming TMDB endorsement | `frontend/tests/components/Footer.test.tsx` | Pass |
| TC-008 | NFR-001 | SPEC-001 | integration | Inspect HTTP response headers from `/api/v1/health` and auth endpoints | Security headers (`X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`) present | `backend/src/test/java/com/moviewebsite/api/common/HealthControllerTest.java` | Pass |
| TC-009 | FR-001 | SPEC-002 | integration | Call `GET /api/v1/movies/collections/{type}` for `trending`, `popular`, `top-rated`, `upcoming` against WireMock TMDB | Each returns `200 OK` with `PagedResponse<MovieSummaryDto>` | `backend/src/test/java/com/moviewebsite/api/movie/MovieControllerWireMockTest.java` | Pass |
| TC-010 | FR-001 | SPEC-002 | integration | Call `GET /api/v1/movies/collections/unknown` | Returns `400 Bad Request` (`INVALID_COLLECTION`) | `backend/src/test/java/com/moviewebsite/api/movie/MovieControllerWireMockTest.java` | Pass |
| TC-011 | FR-001, NFR-004 | SPEC-002 | e2e | Open `/` with mocked collections, empty response, and error response | Displays hero + 4 collections, skeletons during load, empty state, and retry error banner | `frontend/tests/components/HomeDiscoveryClient.test.tsx` + `tests/e2e/home-discovery.spec.ts` | Pass |
| TC-012 | FR-002 | SPEC-002 | integration | Call `GET /api/v1/movies/search` with valid query, blank query, and 101-char query | Valid returns `200` paginated matches; blank or `>100` chars returns `400` | `backend/src/test/java/com/moviewebsite/api/movie/MovieControllerWireMockTest.java` | Pass |
| TC-013 | FR-002, NFR-004 | SPEC-002 | e2e | Navigate to `/search`, submit matching query, non-matching query, and simulated API failure | Displays results, clear no-results state, and recoverable error state | `frontend/tests/components/SearchClient.test.tsx` + `tests/e2e/search-discover-detail.spec.ts` | Pass |
| TC-014 | FR-012 | SPEC-002 | integration | Call `GET /api/v1/movies/genres` twice within cache TTL | Both return `200 OK` genre list; WireMock receives only 1 upstream call | `backend/src/test/java/com/moviewebsite/api/movie/MovieControllerWireMockTest.java` | Pass |
| TC-015 | FR-012 | SPEC-002 | integration | Call `GET /api/v1/movies/discover` with `genreId`, `year`, and allowlisted `sortBy`, plus invalid `sortBy` | Valid params return `200` filtered/sorted page; unsupported `sortBy` returns `400` | `backend/src/test/java/com/moviewebsite/api/movie/MovieControllerWireMockTest.java` | Pass |
| TC-016 | FR-003 | SPEC-002 | integration | Call `GET /api/v1/movies/550` with WireMock credits & YouTube videos | Returns `200` `MovieDetailDto` with genres, top 12 cast, and official YouTube trailers | `backend/src/test/java/com/moviewebsite/api/movie/MovieControllerWireMockTest.java` | Pass |
| TC-017 | FR-003 | SPEC-002 | integration | Call `GET /api/v1/movies/0` and `GET /api/v1/movies/99999999` (TMDB 404) | Returns `400 Bad Request` for `0` and `404 Not Found` for absent movie | `backend/src/test/java/com/moviewebsite/api/movie/MovieControllerWireMockTest.java` | Pass |
| TC-018 | FR-003, NFR-003 | SPEC-002 | unit | Render movie detail view with null `posterPath`, `runtimeMinutes`, empty `cast`, and empty `videos` | Renders cleanly with placeholder artwork and no crash | `frontend/tests/components/MovieDetailClient.test.tsx` + `tests/e2e/search-discover-detail.spec.ts` | Pass |
| TC-019 | NFR-003 | SPEC-002 | integration | Simulate TMDB read timeout, `429`, `500`, and malformed JSON in WireMock | Backend returns safe `502`/`503` `ErrorResponse` with zero secrets or stack traces | `backend/src/test/java/com/moviewebsite/api/movie/MovieControllerWireMockTest.java` | Pass |
| TC-020 | NFR-003 | SPEC-002 | unit | Invoke `MovieService.getCollection` and `getMovieDetail` twice identically within TTL | Second call served from Caffeine cache without hitting TMDB client | `backend/src/test/java/com/moviewebsite/api/movie/MovieControllerWireMockTest.java` + `MovieServiceUnitTest.java` | Pass |
| TC-021 | FR-004, NFR-001 | SPEC-003 | integration | `POST /api/v1/auth/register` with valid email, displayName, and password | Returns `201 Created`; DB row has lowercase email, `USER` role, and BCrypt hash (not plaintext) | `AuthControllerSecurityTest.java` + `AuthAndSessionIT.java` | Pass |
| TC-022 | FR-004 | SPEC-003 | integration | `POST /api/v1/auth/register` twice with `"User@Example.com"` and `"user@example.com"` | Second request fails with `409 Conflict` (`EMAIL_ALREADY_EXISTS`) | `AuthControllerSecurityTest.java` + `AuthAndSessionIT.java` | Pass |
| TC-023 | FR-004 | SPEC-003 | integration | `POST /api/v1/auth/register` with bad email, 1-char displayName, and 7-char password | Returns `400 Bad Request` with `fieldErrors` | `AuthControllerSecurityTest.java` + `AuthAndSessionIT.java` | Pass |
| TC-024 | FR-005, NFR-001 | SPEC-003 | integration | `POST /api/v1/auth/login` with valid credentials | Returns `200`, sets `HttpOnly` `SameSite=Lax` `access_token` & `refresh_token` cookies, persists SHA-256 token hash | `AuthControllerSecurityTest.java` + `AuthAndSessionIT.java` | Pass |
| TC-025 | FR-005 | SPEC-003 | integration | `POST /api/v1/auth/login` with wrong password vs unknown email | Both return identical generic `401 Unauthorized` response | `AuthControllerSecurityTest.java` + `AuthAndSessionIT.java` | Pass |
| TC-026 | FR-005 | SPEC-003 | integration | Send 5 failed login attempts then 6th attempt within 15 min | 6th attempt returns `429 Too Many Requests` | `AuthControllerSecurityTest.java` + `AuthAndSessionIT.java` | Pass |
| TC-027 | FR-014 | SPEC-003 | integration | Call `POST /api/v1/auth/refresh` with valid refresh cookie + CSRF header | Old DB token marked `revoked_at`, new DB row created in same `family_id`, new cookies issued | `AuthControllerSecurityTest.java` + `AuthAndSessionIT.java` | Pass |
| TC-028 | FR-014, NFR-001 | SPEC-003 | integration | Replay previously rotated (revoked) refresh cookie on `POST /api/v1/auth/refresh` | Returns `401`, revokes all active tokens in `family_id`, clears cookies | `AuthControllerSecurityTest.java` + `AuthAndSessionIT.java` | Pass |
| TC-029 | FR-006 | SPEC-003 | integration | Call `POST /api/v1/auth/logout` with valid session + CSRF header, then call `POST /auth/refresh` | Logout returns `204` & clears cookies; DB token revoked; subsequent refresh returns `401` | `AuthControllerSecurityTest.java` + `AuthAndSessionIT.java` | Pass |
| TC-030 | NFR-001 | SPEC-003 | integration | Call cookie-authenticated state-changing endpoint without `X-CSRF-TOKEN` | Rejected with `403 Forbidden` | `AuthControllerSecurityTest.java` + `AuthAndSessionIT.java` | Pass |
| TC-031 | FR-015, NFR-002 | SPEC-003 | integration | Call `GET /api/v1/users/me` authenticated vs anonymous | Authenticated returns `200` safe `UserProfileDto` (no hash); anonymous returns `401` | `AuthControllerSecurityTest.java` + `AuthAndSessionIT.java` | Pass |
| TC-032 | NFR-001 | SPEC-003 | unit | Capture logs during register/login/refresh/error flows | Zero occurrences of raw password, `JWT_SECRET`, `TMDB_API_KEY`, or raw refresh token | `backend/src/test/java/com/moviewebsite/api/auth/SensitiveLoggingTest.java` | Pass |
| TC-033 | FR-004, FR-005, FR-006, FR-015 | SPEC-003 | e2e | Register via UI, sign in, reload `/account`, sign out | Session persists across reload; after sign-out `/account` redirects to `/login` | `frontend/tests/components/AuthFlow.test.tsx` + `frontend/tests/e2e/auth.spec.ts` | Pass |
| TC-034 | FR-007 | SPEC-004 | integration | `POST /api/v1/users/me/watchlist` with `{ tmdbMovieId: 550 }` | Returns `201 Created`; DB stores `(user_id, 550)` + `movie_title`, `poster_path`, `release_year` | `backend/src/test/java/com/moviewebsite/api/watchlist/WatchlistControllerIT.java` | Pass |
| TC-035 | FR-007 | SPEC-004 | integration | `POST /api/v1/users/me/watchlist` twice for same user and movie | Second call returns `409 Conflict`; only 1 row exists in DB | `backend/src/test/java/com/moviewebsite/api/watchlist/WatchlistControllerIT.java` | Pass |
| TC-036 | FR-007, FR-008, FR-009, NFR-002 | SPEC-004 | integration | Call `GET`, `POST`, `GET .../status`, `DELETE` watchlist endpoints anonymously | All return `401 Unauthorized` | `backend/src/test/java/com/moviewebsite/api/watchlist/WatchlistControllerIT.java` | Pass |
| TC-037 | FR-008, NFR-002 | SPEC-004 | integration | User A & User B each save movies; User A calls `GET /api/v1/users/me/watchlist?userId=<userB>` | Returns only User A's paginated movies newest-first; User B's items never leak | `backend/src/test/java/com/moviewebsite/api/watchlist/WatchlistControllerIT.java` | Pass |
| TC-038 | FR-009, NFR-002 | SPEC-004 | integration | User A calls `DELETE /users/me/watchlist/{id}` for own item vs User B's item | Own item returns `204` and deletes row; User B's item returns `404` and remains in DB | `backend/src/test/java/com/moviewebsite/api/watchlist/WatchlistControllerIT.java` | Pass |
| TC-039 | FR-007, FR-008, FR-009 | SPEC-004 | e2e | Signed-in user adds movie on `/movies/550`, verifies `/watchlist`, removes movie | Toggle updates, movie appears on `/watchlist`, removal leaves empty state | `frontend/tests/components/WatchlistFlow.test.tsx` + `frontend/tests/e2e/watchlist.spec.ts` | Pass |
| TC-040 | FR-013 | SPEC-005 | integration | Anonymously call `GET /api/v1/movies/550/reviews` with 2 reviews and for movie with 0 reviews | Returns `200`, `averageRating`, `reviewCount`, `isOwner=false`, no emails; empty movie returns `reviewCount: 0` | `backend/src/test/java/com/moviewebsite/api/review/ReviewControllerIT.java` | Pass |
| TC-041 | FR-010 | SPEC-005 | integration | Authenticated user calls `POST /api/v1/movies/550/reviews` with `rating: 5` and text | Returns `201 Created` `ReviewDto` (`isOwner: true`) persisted in DB | `backend/src/test/java/com/moviewebsite/api/review/ReviewControllerIT.java` | Pass |
| TC-042 | FR-010 | SPEC-005 | integration | `POST /movies/550/reviews` with rating `0` or `6`, `content` 2001 chars, anonymous caller, and duplicate submission | Returns `400` for invalid rating/length, `401` for anonymous, `409` for duplicate | `backend/src/test/java/com/moviewebsite/api/review/ReviewControllerIT.java` | Pass |
| TC-043 | FR-011 | SPEC-005 | integration | Owner calls `PATCH /api/v1/reviews/{reviewId}` with updated rating & content | Returns `200 OK`, DB updated, `updatedAt >= createdAt` | `backend/src/test/java/com/moviewebsite/api/review/ReviewControllerIT.java` | Pass |
| TC-044 | FR-011 | SPEC-005 | integration | Owner calls `DELETE /api/v1/reviews/{reviewId}` | Returns `204 No Content`, review removed from DB | `backend/src/test/java/com/moviewebsite/api/review/ReviewControllerIT.java` | Pass |
| TC-045 | FR-011, NFR-002 | SPEC-005 | integration | Non-owner calls `PATCH` or `DELETE /api/v1/reviews/{reviewId}` | Returns `403 Forbidden`, review remains untouched in DB | `backend/src/test/java/com/moviewebsite/api/review/ReviewControllerIT.java` | Pass |
| TC-046 | FR-010, FR-011, FR-013 | SPEC-005 | e2e | Guest views public reviews; signed-in user creates, edits, and deletes own review on `/movies/550` | Public reviews visible to guest; owner CRUD updates list and aggregate score | `frontend/tests/components/MovieReviewsSection.test.tsx` + `frontend/tests/e2e/reviews.spec.ts` | Pass |
| TC-047 | NFR-004 | SPEC-001 | e2e | BUG-001: Load all 8 routes at `375`/`768`/`1280` signed out and signed in; sweep signed-in widths `768`–`1023` with quick search focused | `scrollWidth − innerWidth ≤ 0` everywhere; header `Sign out` visible, one line, inside viewport at ≥768px | `frontend/tests/e2e/nfr004-responsive-a11y.spec.ts` | Pass |
| TC-048 | NFR-004 | SPEC-002 | e2e + unit | BUG-002: Open trailer dialog by keyboard; Tab/Shift+Tab repeatedly; focus a focus guard; press Escape | Focus never leaves `role=dialog`; guards return focus to first/last control; Escape closes and focus returns to `Watch Trailer` | `frontend/tests/e2e/nfr004-responsive-a11y.spec.ts` + `frontend/tests/components/Nfr004A11yRegressions.test.tsx` | Pass |
| TC-049 | NFR-004 | SPEC-003 | e2e + unit | BUG-003: Submit empty `/login` and `/register` forms (and register with only display name) | First invalid field focused; `aria-invalid=true`; error text exposed as accessible description via `aria-describedby` | `frontend/tests/e2e/nfr004-responsive-a11y.spec.ts` + `frontend/tests/components/Nfr004A11yRegressions.test.tsx` | Pass |
| TC-050 | NFR-004 | SPEC-005 | e2e + unit | BUG-004: Tab into star rating; press ArrowRight/ArrowLeft/Home/End; Tab out | Exactly one star tabbable; arrows move focus and set `aria-checked` (wrapping); one Tab leaves the group | `frontend/tests/e2e/nfr004-responsive-a11y.spec.ts` + `frontend/tests/components/Nfr004A11yRegressions.test.tsx` | Pass |
| TC-051 | NFR-004 | SPEC-001 | e2e + unit | BUG-005: At `375px` open the mobile menu by keyboard and press Escape | Menu closes, `aria-expanded=false`, focus returns to the toggle | `frontend/tests/e2e/nfr004-responsive-a11y.spec.ts` + `frontend/tests/components/Nfr004A11yRegressions.test.tsx` | Pass |
| TC-052 | NFR-004 | SPEC-001 | e2e + unit | BUG-006: Render footer on `/`; fetch the logo asset | Official unmodified TMDB SVG served as `image/svg+xml` with alt text, shorter than the CineVault brand mark, next to the non-endorsement notice | `frontend/tests/e2e/nfr004-responsive-a11y.spec.ts` + `frontend/tests/components/Nfr004A11yRegressions.test.tsx` + `Footer.test.tsx` | Pass |
| TC-053 | NFR-004 | SPEC-002 | e2e + unit | BUG-007: Render poster-less movie cards on `/search` and a standalone missing poster | Card link named `Title, Year, TMDB rating N out of 10` with no `No Poster` text; standalone placeholder is `role=img` `No poster available for Title` | `frontend/tests/e2e/nfr004-responsive-a11y.spec.ts` + `frontend/tests/components/Nfr004A11yRegressions.test.tsx` | Pass |

## 3. Test Data & Environments

- Use synthetic users and test-only credentials.
- Use WireMock/MockWebServer TMDB responses for deterministic unit/integration tests and Playwright route mocks or WireMock in CI.
- Use Testcontainers PostgreSQL 16 for backend integration tests; never run tests against production data.
- Do not commit real API keys or user data.

## 4. Manual Test Checklist

> Expanded per-route checklist with agent pre-check results and owner sign-off: `docs/verify/VERIFY-2026-12-07-nfr004-manual-acceptance.md` (owner review pending; boxes below stay unchecked until owner sign-off).

- [ ] Core pages (`/`, `/discover`, `/search`, `/movies/[id]`, `/login`, `/register`, `/watchlist`, `/account`) work at mobile (`375px`), tablet (`768px`), and desktop (`1280px+`) viewport sizes.
- [ ] Keyboard-only navigation can reach and operate navbar, search, filters, trailer modal, watchlist toggle, and review star picker.
- [ ] Loading skeletons, empty, not-found, and provider-error retry states are clear.
- [ ] Anonymous users cannot access protected operations or read another user's watchlist.
- [ ] Users cannot modify or delete another user's watchlist or reviews.
- [ ] No secrets appear in browser bundles, client logs, or server logs.
- [ ] TMDB attribution notice and logo comply with TMDB brand & API terms without implying endorsement.

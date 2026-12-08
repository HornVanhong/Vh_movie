# Functional Requirements Document (FRD)

> **Project:** Movie Website
> **Owner:** Human project owner
> **Status:** Approved
> **Last Updated:** 2026-12-08

Defines exact system behaviour. Every FR/NFR links to a PRD. FR-001–FR-015 and NFR-001–NFR-005 are Approved or Verified by the human project owner; FR-016–FR-029 and NFR-006 (Increment D) were approved on 2026-12-08. FR-005, FR-011, FR-013, FR-014 and NFR-002 were amended by approved change requests and were re-verified under SPEC-006 on 2026-12-08, together with FR-016–FR-029. NFR-004 and NFR-006 were verified after the owner's manual sign-off on 2026-12-08 (TC-103). All FR-001–FR-029 and NFR-001–NFR-006 are now `Verified`. FR-030–FR-043 and NFR-007 (Increment E, admin movie catalogue, `CHORE-021`) were approved on 2026-12-08, with change requests OQ-FRD-022–OQ-FRD-027. The amended FR-007–FR-011, FR-013, FR-018, FR-022, FR-025–FR-028 and NFR-006 are back to `Approved` until re-verified under SPEC-007.

## 1. Functional Requirements

### FR-001: Display movie collections
- **Links:** PRD-001
- **Description:** The system shall display the four approved homepage movie collections (`trending`, `popular`, `top-rated`, `upcoming`) using movie metadata returned by TMDB via the backend with short-TTL server-side caching.
- **Inputs / Outputs:** Collection type (`trending | popular | top-rated | upcoming`), optional page (`>= 1`); paginated list of movie summaries.
- **Business rules / validation:** Reject unsupported collection names with `400 Bad Request`; missing optional movie fields must not prevent other cards from rendering.
- **Errors:** Show a recoverable error state if the provider request fails.
- **Acceptance criteria:**
  - Given TMDB returns results for `trending`, `popular`, `top-rated`, and `upcoming`, when a visitor opens the home page, then all four collections and their movie cards are displayed.
  - Given TMDB returns no results for a collection, when the page loads, then an empty state is displayed.
  - Given TMDB is unavailable, when the page loads, then an error state is displayed without exposing secrets or stack traces.
- **Priority:** Must
- **Status:** Verified

### FR-002: Search movies by title
- **Links:** PRD-002
- **Description:** The system shall allow a visitor to search the movie catalogue by title query.
- **Inputs / Outputs:** Nonblank search query (`1–100` characters), optional release year filter, page (`>= 1`); paginated movie results.
- **Business rules / validation:** Trim whitespace, reject blank queries or queries exceeding `100` characters (`400 Bad Request`), and bound page numbers (`1–500`).
- **Errors:** Display no-results and recoverable provider-error states.
- **Acceptance criteria:**
  - Given a valid nonblank query, when a visitor submits search, then matching paginated results are displayed.
  - Given a query with no matches, when search completes, then a no-results state is displayed.
  - Given a TMDB timeout or failure, when search is requested, then the UI displays a recoverable error state.
- **Priority:** Must
- **Status:** Verified

### FR-003: View movie details
- **Links:** PRD-003
- **Description:** The system shall display a detail page for a selected movie using its positive numeric TMDB movie identifier, including core metadata, genres, runtime, ratings, available cast, and legitimate trailer embeds.
- **Inputs / Outputs:** Numeric TMDB movie ID (`> 0`); movie detail DTO including genres, top-billed cast, and official trailer video metadata when available.
- **Business rules / validation:** Validate positive numeric provider ID format (`400 Bad Request` on invalid ID); treat TMDB data as untrusted; handle missing optional fields (poster, backdrop, runtime, cast, trailer).
- **Errors:** Return `404 Not Found` for absent movie IDs and safe `502`/`503` responses on provider outage without exposing internal errors.
- **Acceptance criteria:**
  - Given a valid TMDB movie ID, when a visitor opens the detail page, then available metadata, genres, cast, and trailer embed/link (when available) are displayed.
  - Given a movie ID that does not exist in TMDB, when the detail page is requested, then a not-found state is displayed.
  - Given optional fields such as cast or trailer are absent, when details render, then the page renders cleanly without errors.
- **Priority:** Must
- **Status:** Verified

### FR-004: Register an account
- **Links:** PRD-004
- **Description:** The system shall allow a visitor to create an account using email, display name, and password.
- **Inputs / Outputs:** `email` (valid email, max `255` chars), `displayName` (`2–50` chars), `password` (`8–128` chars); created user summary DTO (`id`, `email`, `displayName`, `role`).
- **Business rules / validation:** Normalize email (`trim().toLowerCase()`); enforce unique normalized email; hash password using Spring Security adaptive hashing (BCrypt/Argon2id); assign default role `USER`.
- **Errors:** Return `409 Conflict` (or safe validation error) for duplicate email and `400 Bad Request` with field-level validation errors for invalid inputs without exposing internal details.
- **Acceptance criteria:**
  - Given valid registration details for an unused email, when the visitor submits registration, then an account is created with `USER` role and an adaptive password hash.
  - Given an already registered email (case-insensitive), when registration is submitted, then the request is rejected safely without creating a duplicate account.
  - Given invalid email, display name, or password length, when registration is submitted, then field-level validation errors are returned.
- **Priority:** Must
- **Status:** Verified

### FR-005: Authenticate a user
- **Links:** PRD-004
- **Description:** The system shall authenticate a registered user via email and password and establish a session using HttpOnly Secure cookies containing a short-lived JWT access token and a DB-backed rotating refresh token.
- **Inputs / Outputs:** `email`, `password`; `HttpOnly`, `Secure`, `SameSite` auth cookies + safe user summary DTO.
- **Business rules / validation:** Verify password hash; enforce login rate limiting (max `5` failed attempts per `15` minutes per IP/account key); store only hashed refresh tokens in PostgreSQL; never log credentials or tokens. An account whose status is not `ACTIVE` is refused with the same generic `401`. *(Amended 2026-12-08, OQ-FRD-013; re-verified under SPEC-006 on 2026-12-08.)*
- **Errors:** Return `401 Unauthorized` with a generic error for invalid credentials; return `429 Too Many Requests` when rate limit is exceeded.
- **Acceptance criteria:**
  - Given valid credentials, when a user signs in, then HttpOnly Secure access and refresh cookies are set and the refresh token hash is persisted in PostgreSQL.
  - Given invalid credentials, when sign-in is attempted, then authentication fails with a generic `401` error.
  - Given repeated failed attempts beyond the threshold, when another attempt occurs, then `429 Too Many Requests` is returned.
- **Priority:** Must
- **Status:** Verified

### FR-006: End a user session
- **Links:** PRD-004
- **Description:** The system shall allow an authenticated user to sign out, revoking their DB-backed refresh token and clearing auth cookies.
- **Inputs / Outputs:** Authenticated sign-out request (with valid CSRF protection); cleared cookies and `204 No Content` / success response.
- **Business rules / validation:** Mark the matching refresh token record revoked in PostgreSQL; clear both access and refresh cookies (`Max-Age=0`).
- **Errors:** Repeated or already-logged-out sign-out requests clear cookies safely without server error.
- **Acceptance criteria:**
  - Given an authenticated user, when sign-out completes, then the DB refresh token is marked revoked and auth cookies are cleared.
  - Given a revoked refresh token, when refresh or protected endpoints are requested without a valid access token, then access is denied.
- **Priority:** Must
- **Status:** Verified

### FR-007: Add a movie to a watchlist
- **Links:** PRD-005
- **Description:** The system shall allow an authenticated user to add a movie to their own watchlist, storing the TMDB movie ID and minimal display snapshot fields, or the ID of a published catalogue entry.
- **Inputs / Outputs:** Authenticated principal and exactly one of `tmdbMovieId` (`> 0`) or a catalogue entry ID; saved watchlist item DTO.
- **Business rules / validation:** Derive user identity exclusively from the authenticated principal; verify movie exists via TMDB (or cached summary) and store minimal display snapshot (`title`, `posterPath`, `releaseYear`) subject to TMDB terms; enforce uniqueness on `(user_id, tmdb_movie_id)`. For a catalogue entry, the entry must be `PUBLISHED` (`404` otherwise) and no snapshot is stored; uniqueness applies per user per catalogue entry (FR-040). *(Amended 2026-12-08, OQ-FRD-022; re-verification pending under SPEC-007.)*
- **Errors:** Reject unauthenticated requests (`401`); return `409 Conflict` (or idempotent result per SPEC) for duplicates without creating duplicate rows.
- **Acceptance criteria:**
  - Given an authenticated user and valid movie ID, when the user adds the movie, then the watchlist entry and display snapshot are saved for that user.
  - Given the movie is already saved by that user, when the user adds it again, then no duplicate entry is created.
  - Given an unauthenticated visitor, when add-to-watchlist is requested, then access is denied (`401`).
- **Priority:** Must
- **Status:** Approved

### FR-008: List a user's watchlist
- **Links:** PRD-005
- **Description:** The system shall return the authenticated user's paginated watchlist ordered by newest added first.
- **Inputs / Outputs:** Authenticated principal, pagination (`page`, `size`); paginated list of watchlist item DTOs.
- **Business rules / validation:** Scope query strictly to the authenticated principal's `userId`; bound page size (`1–50`). Each item states whether it is a TMDB movie or a catalogue entry and carries that movie's ID; items of `ARCHIVED` catalogue entries are left out (FR-042). *(Amended 2026-12-08, OQ-FRD-022; re-verification pending under SPEC-007.)*
- **Errors:** Reject unauthenticated requests (`401`); handle missing optional poster fields gracefully.
- **Acceptance criteria:**
  - Given a user with saved movies, when they request their watchlist, then only their saved movies are returned.
  - Given a user with no saved movies, when they request their watchlist, then an empty page is returned.
  - Given another user's identifier is supplied as a query or body parameter, when the endpoint is called, then it is ignored or rejected and never exposes another user's data.
- **Priority:** Must
- **Status:** Approved

### FR-009: Remove a movie from a watchlist
- **Links:** PRD-005
- **Description:** The system shall allow an authenticated user to remove a movie from their own watchlist.
- **Inputs / Outputs:** Authenticated principal and `tmdbMovieId` or a catalogue entry ID; `204 No Content` removal result.
- **Business rules / validation:** Scope delete strictly to `(authenticated userId, movie)`. *(Amended 2026-12-08, OQ-FRD-022; re-verification pending under SPEC-007.)*
- **Errors:** Reject unauthenticated requests (`401`); return `404 Not Found` when the entry does not exist for that user.
- **Acceptance criteria:**
  - Given a user has saved a movie, when they remove it, then it is deleted from their watchlist.
  - Given a user attempts to remove a movie saved only by another user, when the request is made, then `404` is returned and no other user's data is modified.
- **Priority:** Must
- **Status:** Approved

### FR-010: Submit a movie review
- **Links:** PRD-006
- **Description:** The system shall allow an authenticated user to submit one rating (`1–5` integer stars) and optional review text for a movie.
- **Inputs / Outputs:** Authenticated principal, `tmdbMovieId` or a catalogue entry ID, `rating` (`1–5`), optional `content` (max `2000` chars); created review DTO.
- **Business rules / validation:** Enforce `1 <= rating <= 5`, optional trimmed text `<= 2000` chars, and unique `(user_id, tmdb_movie_id)` constraint (one review per user per movie). A catalogue entry must be `PUBLISHED` (`404` otherwise); uniqueness applies per user per catalogue entry (FR-041). *(Amended 2026-12-08, OQ-FRD-023; re-verification pending under SPEC-007.)*
- **Errors:** Return `400 Bad Request` for invalid rating/text, `401 Unauthorized` for anonymous users, and `409 Conflict` if the user already reviewed the movie.
- **Acceptance criteria:**
  - Given valid review data (`1–5` rating) and no prior review by the user for that movie, when an authenticated user submits it, then the review is persisted and returned.
  - Given a rating outside `1–5` or text exceeding `2000` characters, when submitted, then validation rejects it with `400 Bad Request`.
  - Given the user has already reviewed the movie, when they submit a second review, then `409 Conflict` is returned.
  - Given an unauthenticated visitor, when review submission is attempted, then `401 Unauthorized` is returned.
- **Priority:** Must
- **Status:** Approved

### FR-011: Edit or delete an owned review
- **Links:** PRD-006
- **Description:** The system shall allow an authenticated user to edit or delete only their own review.
- **Inputs / Outputs:** Authenticated principal, `reviewId`, updated `rating` (`1–5`) and optional `content` (`<= 2000` chars) for edit, or delete request.
- **Business rules / validation:** Derive user identity from the authenticated principal and verify `review.userId == principal.userId` on both edit and delete; update `updated_at` timestamp on edit. The owner cannot edit a review hidden by a moderator; deleting it is allowed. *(Amended 2026-12-08, OQ-FRD-017; re-verified under SPEC-006 on 2026-12-08.)* While the review's catalogue entry is `ARCHIVED`, editing or deleting it returns `404` (FR-042). *(Amended 2026-12-08, OQ-FRD-023; re-verification pending under SPEC-007.)*
- **Errors:** Return `401 Unauthorized` for anonymous users, `403 Forbidden` if authenticated user is not the review owner, `404 Not Found` if review ID does not exist, and `409 Conflict` when the owner edits a hidden review.
- **Acceptance criteria:**
  - Given a user owns a review, when they edit it with valid data, then the review is updated.
  - Given a user owns a review, when they delete it, then the review is removed.
  - Given a user does not own a review, when they attempt to edit or delete it, then `403 Forbidden` is returned and no data changes.
- **Priority:** Must
- **Status:** Approved

### FR-012: Browse and filter movies by genre and sort order
- **Links:** PRD-002
- **Description:** The system shall allow visitors to retrieve official movie genres and browse movies filtered by genre and/or release year and sorted by supported criteria.
- **Inputs / Outputs:** Genre list request (`GET /movies/genres`), discover request (`genreId`, optional `year`, `sortBy`, `page`); paginated movie summaries.
- **Business rules / validation:** Allowlist supported sort values (e.g., `popularity.desc`, `vote_average.desc`, `primary_release_date.desc`, `revenue.desc`); reject invalid `genreId`, `year`, or `sortBy` with `400 Bad Request`.
- **Errors:** Show empty state if no movies match filters and recoverable error state if TMDB fails.
- **Acceptance criteria:**
  - Given valid genre and sort parameters, when a visitor browses the catalogue, then matching paginated movies in the requested order are displayed.
  - Given an unsupported `sortBy` value, when the request is sent, then `400 Bad Request` is returned.
- **Priority:** Must
- **Status:** Verified

### FR-013: View public movie reviews
- **Links:** PRD-006
- **Description:** The system shall allow any visitor (anonymous or authenticated) to read paginated reviews and aggregate local rating statistics for a movie.
- **Inputs / Outputs:** `tmdbMovieId` or a catalogue entry ID, pagination (`page`, `size`); public review DTO list (`id`, `authorDisplayName`, `rating`, `content`, `createdAt`, `updatedAt`, `isOwner`) and summary (`averageRating`, `reviewCount`).
- **Business rules / validation:** Never expose user emails, password hashes, or internal user roles in public review responses; order newest or recently updated first. Reviews hidden by a moderator are excluded from the list and the summary (FR-025), except that the signed-in author receives their own hidden review (FR-026). *(Amended 2026-12-08, OQ-FRD-014; re-verified under SPEC-006 on 2026-12-08.)* Reviews of an `ARCHIVED` catalogue entry are not returned (FR-042). *(Amended 2026-12-08, OQ-FRD-023; re-verification pending under SPEC-007.)*
- **Errors:** Return empty list with `reviewCount: 0` when a movie has no reviews; return `400 Bad Request` for invalid movie ID.
- **Acceptance criteria:**
  - Given a movie has submitted reviews, when an anonymous or authenticated visitor opens the movie page, then reviews and aggregate rating summary are returned without user email addresses.
  - Given a movie has no reviews, when reviews are requested, then an empty list and `reviewCount: 0` are returned.
- **Priority:** Must
- **Status:** Approved

### FR-014: Refresh an authenticated session
- **Links:** PRD-004
- **Description:** The system shall allow a client with a valid HttpOnly refresh cookie to obtain a rotated refresh token and a new short-lived JWT access token.
- **Inputs / Outputs:** Refresh token cookie (plus CSRF protection); new rotated HttpOnly access and refresh cookies.
- **Business rules / validation:** Look up hashed refresh token in PostgreSQL; reject expired or revoked tokens; revoke the old token upon rotation; if a previously rotated/revoked token is replayed, revoke active tokens for that token family/user and deny access. Refresh is refused with `401` and cookies cleared when the user is not `ACTIVE`. *(Amended 2026-12-08, OQ-FRD-013; re-verified under SPEC-006 on 2026-12-08.)*
- **Errors:** Return `401 Unauthorized` and clear cookies when refresh token is missing, expired, or revoked.
- **Acceptance criteria:**
  - Given a valid unrevoked refresh cookie, when refresh is called, then the old refresh token is revoked and new access + refresh cookies are issued.
  - Given an expired or already-revoked refresh token, when refresh is called, then `401 Unauthorized` is returned and cookies are cleared.
- **Priority:** Must
- **Status:** Verified

### FR-015: Retrieve current authenticated user profile
- **Links:** PRD-004
- **Description:** The system shall return the currently authenticated user's safe profile details.
- **Inputs / Outputs:** Authenticated principal; user profile DTO (`id`, `email`, `displayName`, `role`).
- **Business rules / validation:** Require valid authenticated session; never return `passwordHash` or token values.
- **Errors:** Return `401 Unauthorized` when unauthenticated.
- **Acceptance criteria:**
  - Given an authenticated user, when `GET /users/me` is called, then their profile DTO is returned.
  - Given an unauthenticated visitor, when `GET /users/me` is called, then `401 Unauthorized` is returned.
- **Priority:** Must
- **Status:** Verified

### FR-016: Restrict the admin API to active administrators
- **Links:** PRD-007, PRD-008, PRD-009, PRD-010
- **Description:** The system shall serve admin API endpoints (`/api/v1/admin/**`) only to an authenticated user whose currently stored role is `ADMIN` and whose currently stored status is `ACTIVE`.
- **Inputs / Outputs:** Any admin API request; the requested data, or a standard error envelope.
- **Business rules / validation:** The decision uses the stored role and status (FR-021), not only token claims. State-changing admin requests require a valid CSRF token, like every other cookie-authenticated write.
- **Errors:** `401 Unauthorized` for anonymous requests; `403 Forbidden` for authenticated non-administrators and for writes with a missing or invalid CSRF token. Errors never contain stack traces or admin data.
- **Acceptance criteria:**
  - Given an anonymous visitor, when any admin endpoint is called, then `401` is returned.
  - Given an active user with role `USER`, when any admin endpoint is called, then `403` is returned and no admin data is in the body.
  - Given an active user with role `ADMIN`, when an admin read endpoint is called, then `200` is returned.
  - Given an administrator, when an admin write is sent without a valid CSRF token, then `403` is returned and nothing changes.
- **Priority:** Must
- **Status:** Verified

### FR-017: Promote the bootstrap administrator at startup
- **Links:** PRD-007
- **Description:** At startup, the system shall promote the registered account whose email matches the optional `ADMIN_BOOTSTRAP_EMAIL` setting to role `ADMIN`.
- **Inputs / Outputs:** `ADMIN_BOOTSTRAP_EMAIL` (optional; trimmed and lower-cased like registration emails); the matching account's role, and an audit entry.
- **Business rules / validation:** No password, hash, or token is read from configuration or migrations. Unset or blank setting: no change. Account with role `USER` and status `ACTIVE`: promoted, with one `ADMIN_BOOTSTRAPPED` audit entry recorded with a system actor (FR-027). Account already `ADMIN`: no change and no new audit entry. No matching account, or a `SUSPENDED` account: no change and a warning log line that does not contain the email address (OQ-FRD-020). Startup succeeds in every case.
- **Errors:** None user-facing; failures never stop the application from starting.
- **Acceptance criteria:**
  - Given `ADMIN_BOOTSTRAP_EMAIL` names an active `USER` account, when the application starts, then that account's role is `ADMIN` and exactly one `ADMIN_BOOTSTRAPPED` audit entry exists for it.
  - Given the account is already `ADMIN`, when the application starts again, then nothing changes and no audit entry is added.
  - Given the setting is unset or names no account, when the application starts, then no role changes, the application starts, and no log line contains the configured email.
- **Priority:** Must
- **Status:** Verified

### FR-018: Show admin dashboard summary counts
- **Links:** PRD-007
- **Description:** The system shall return summary counts of application-owned data to an administrator.
- **Inputs / Outputs:** Admin request; `totalUsers`, `activeUsers`, `suspendedUsers`, `adminUsers`, `totalReviews`, `visibleReviews`, `hiddenReviews`, `watchlistItems`, `usersWithWatchlistItems`, `publishedMovies`, `draftMovies`, `archivedMovies`, `generatedAt`. *(Amended 2026-12-08, OQ-FRD-024; re-verification pending under SPEC-007.)*
- **Business rules / validation:** Counts come only from application-owned tables; no TMDB data is fetched or stored. Counts include every change committed before the request.
- **Errors:** FR-016 errors.
- **Acceptance criteria:**
  - Given 3 active users (one of them the requesting administrator), 1 suspended user, 4 reviews of which 1 is hidden, and 5 watchlist items saved by 2 users, when an administrator requests the summary, then the response reports `totalUsers: 4`, `activeUsers: 3`, `suspendedUsers: 1`, `adminUsers: 1`, `totalReviews: 4`, `visibleReviews: 3`, `hiddenReviews: 1`, `watchlistItems: 5`, `usersWithWatchlistItems: 2`.
  - Given an empty database apart from the administrator, when the summary is requested, then `totalUsers` and `adminUsers` are `1` and all review, watchlist, and catalogue counts are `0`.
  - Given 2 published, 1 draft, and 1 archived catalogue entries, when an administrator requests the summary, then the response reports `publishedMovies: 2`, `draftMovies: 1`, `archivedMovies: 1`.
- **Priority:** Must
- **Status:** Approved

### FR-019: List and search user accounts
- **Links:** PRD-008
- **Description:** The system shall return a paginated list of user account summaries to an administrator, optionally filtered by search text, status, and role.
- **Inputs / Outputs:** Optional `q` (trimmed, `1–100` characters, case-insensitive match on any part of email or display name), optional `status` (`ACTIVE | SUSPENDED`), optional `role` (`USER | ADMIN`), `page` (`>= 1`) and `size` (`1–50`, default `20`), matching the existing watchlist paging convention; page of `id`, `email`, `displayName`, `role`, `status`, `createdAt`, ordered newest account first.
- **Business rules / validation:** Never return password hashes, refresh tokens, or token hashes. Search text is treated as literal text, not a pattern.
- **Errors:** `400 Bad Request` for `q` over `100` characters, an unknown `status` or `role`, or paging outside the bounds; FR-016 errors.
- **Acceptance criteria:**
  - Given accounts `ann@example.com` and `bob@example.com`, when an administrator searches `q=ANN`, then only Ann's summary is returned.
  - Given suspended and active accounts, when an administrator filters `status=SUSPENDED`, then only suspended accounts are returned.
  - Given any search, when the response is inspected, then no field contains a password hash or token value.
  - Given `size=51` or `status=BANNED`, when the request is sent, then `400` is returned.
- **Priority:** Must
- **Status:** Verified

### FR-020: Change a user's account status
- **Links:** PRD-008
- **Description:** The system shall let an administrator set another non-administrator account's status to `ACTIVE` or `SUSPENDED` with a reason.
- **Inputs / Outputs:** Target `userId`, target `status` (`ACTIVE | SUSPENDED`), `reason` (trimmed, `1–500` characters); the updated user summary (FR-019 fields).
- **Business rules / validation:** The status change and its audit entry (`USER_SUSPENDED` or `USER_REACTIVATED`, FR-027) succeed or fail together. Suspending revokes every unrevoked refresh token of the target. Reactivating restores no sessions; the user signs in again. An administrator cannot change their own status. An `ADMIN` target cannot be changed through the portal (OQ-FRD-016). Requesting the status the account already has is rejected with no audit entry (OQ-FRD-018). Suspension does not change the user's reviews (PD-020).
- **Errors:** `400 Bad Request` for an unknown status or a blank or over-long reason; `404 Not Found` for an unknown user; `409 Conflict` for a self-change, an `ADMIN` target, or an unchanged status; FR-016 errors.
- **Acceptance criteria:**
  - Given an active `USER` with two active refresh tokens, when an administrator suspends them with a reason, then the status is `SUSPENDED`, both refresh tokens are revoked, and one `USER_SUSPENDED` audit entry with the reason exists.
  - Given a suspended user, when an administrator reactivates them, then the status is `ACTIVE`, one `USER_REACTIVATED` audit entry exists, and the user can sign in again.
  - Given an administrator, when they try to suspend their own account, then `409` is returned, the status is unchanged, and no audit entry is written.
  - Given a blank reason or one of 501 characters, when the request is sent, then `400` is returned and nothing changes.
- **Priority:** Must
- **Status:** Verified

### FR-021: Apply the stored status and role on every authenticated request
- **Links:** PRD-008, PRD-007
- **Description:** For every request that carries a valid access token, the system shall use the user's currently stored status and role instead of the values in the token.
- **Inputs / Outputs:** Valid access token; the request is handled with the stored role, or treated as unauthenticated.
- **Business rules / validation:** A user whose stored status is `SUSPENDED`, or who no longer exists, is treated as unauthenticated. The stored role decides access (FR-016). A change takes effect on the first request after it is committed (no grace period). Public endpoints stay available to everyone, as for any anonymous visitor. Change Request on FR-005, FR-014, NFR-002: OQ-FRD-013.
- **Errors:** `401 Unauthorized` on protected endpoints for suspended or deleted users.
- **Acceptance criteria:**
  - Given a signed-in user with an unexpired access token, when an administrator suspends them and the user then calls `GET /api/v1/users/me`, then `401` is returned.
  - Given that suspended user, when they request `POST /api/v1/auth/refresh`, then `401` is returned and cookies are cleared.
  - Given that suspended user, when they call a public endpoint such as `GET /api/v1/movies/genres`, then it responds as it does for an anonymous visitor.
  - Given a token whose role claim is `ADMIN` but whose stored role is `USER`, when an admin endpoint is called, then `403` is returned.
- **Priority:** Must
- **Status:** Verified

### FR-022: List reviews for moderation
- **Links:** PRD-009
- **Description:** The system shall return a paginated list of reviews to an administrator, optionally filtered by visibility, movie, and author.
- **Inputs / Outputs:** Optional `visibility` (`VISIBLE | HIDDEN | ALL`, default `ALL`), optional `tmdbMovieId` (`> 0`) or optional catalogue entry ID (not both), optional `authorId` (UUID), `page` (`>= 1`) and `size` (`1–50`, default `20`), matching the existing watchlist paging convention; page of `id`, the movie kind with its `tmdbMovieId` or catalogue entry ID (and, for a catalogue entry, its title and status), `authorId`, `authorDisplayName`, `rating`, `content`, `visibility`, `hiddenAt`, `createdAt`, `updatedAt`, ordered most recently updated first.
- **Business rules / validation:** No author email and no TMDB title is returned or stored. The admin UI links each item to `/movies/{tmdbMovieId}`, or to `/movies/custom/{id}` for a catalogue entry. Reviews of archived catalogue entries are still listed, marked as archived (OQ-FRD-031). *(Amended 2026-12-08, OQ-FRD-023; re-verification pending under SPEC-007.)*
- **Errors:** `400 Bad Request` for an unknown visibility, a non-positive movie ID, a malformed author ID, or paging outside the bounds; FR-016 errors.
- **Acceptance criteria:**
  - Given 2 visible and 1 hidden review, when an administrator filters `visibility=HIDDEN`, then only the hidden review is returned.
  - Given reviews for movies `550` and `13`, when an administrator filters `tmdbMovieId=550`, then only reviews for `550` are returned.
  - Given any review list, when the response is inspected, then it contains no email address.
- **Priority:** Must
- **Status:** Approved

### FR-023: Hide a review
- **Links:** PRD-009
- **Description:** The system shall let an administrator hide a visible review with a reason.
- **Inputs / Outputs:** `reviewId`, `reason` (trimmed, `1–500` characters); the updated moderation item (FR-022 fields).
- **Business rules / validation:** The review's rating and text are kept unchanged. The visibility change, the time it happened, the acting administrator, and the `REVIEW_HIDDEN` audit entry (FR-027) succeed or fail together.
- **Errors:** `400 Bad Request` for a blank or over-long reason; `404 Not Found` for an unknown review; `409 Conflict` if the review is already hidden; FR-016 errors.
- **Acceptance criteria:**
  - Given a visible review, when an administrator hides it with a reason, then it is `HIDDEN`, its content is unchanged, and one `REVIEW_HIDDEN` audit entry with the reason exists.
  - Given a hidden review, when an administrator hides it again, then `409` is returned and no audit entry is added.
- **Priority:** Must
- **Status:** Verified

### FR-024: Restore a hidden review
- **Links:** PRD-009
- **Description:** The system shall let an administrator restore a hidden review to visible with a reason.
- **Inputs / Outputs:** `reviewId`, `reason` (trimmed, `1–500` characters); the updated moderation item.
- **Business rules / validation:** The visibility change and the `REVIEW_RESTORED` audit entry succeed or fail together.
- **Errors:** `400 Bad Request` for a blank or over-long reason; `404 Not Found` for an unknown review; `409 Conflict` if the review is already visible; FR-016 errors.
- **Acceptance criteria:**
  - Given a hidden review, when an administrator restores it with a reason, then it is `VISIBLE`, appears again in public lists and averages, and one `REVIEW_RESTORED` audit entry exists.
  - Given a visible review, when an administrator restores it, then `409` is returned.
- **Priority:** Must
- **Status:** Verified

### FR-025: Exclude hidden reviews from public reviews and rating summary
- **Links:** PRD-009, PRD-006
- **Description:** The system shall leave hidden reviews out of public review lists and out of the `averageRating` and `reviewCount` summary for a movie. Change Request on FR-013: OQ-FRD-014.
- **Inputs / Outputs:** As FR-013.
- **Business rules / validation:** Applies to anonymous and authenticated viewers alike, except the author's own hidden review (FR-026). Applies equally to reviews of catalogue entries (FR-041). *(Amended 2026-12-08, OQ-FRD-023; re-verification pending under SPEC-007.)*
- **Errors:** As FR-013.
- **Acceptance criteria:**
  - Given a movie with reviews rated 5 and 1 where the 1-star review is hidden, when any visitor requests its reviews, then only the 5-star review is listed, `averageRating` is `5.0`, and `reviewCount` is `1`.
  - Given a movie whose only review is hidden, when a visitor requests its reviews, then the list is empty and `reviewCount` is `0`.
- **Priority:** Must
- **Status:** Approved

### FR-026: Show authors their own hidden review
- **Links:** PRD-009, PRD-006
- **Description:** The system shall include the signed-in author's own hidden review, marked as hidden, when that author requests a movie's reviews.
- **Inputs / Outputs:** Authenticated author, `tmdbMovieId` or a catalogue entry ID; their review with a hidden marker, which the UI shows with the notice "Hidden by moderator".
- **Business rules / validation:** No other viewer receives it. The moderation reason is not shown to the author (OQ-FRD-019). FR-010's one-review-per-user-per-movie rule still counts the hidden review. The author cannot edit it (`409 Conflict`) but may delete it, after which they may submit a new review (OQ-FRD-017). *(Amended 2026-12-08, OQ-FRD-023; re-verification pending under SPEC-007.)*
- **Errors:** As FR-013.
- **Acceptance criteria:**
  - Given an author whose review was hidden, when they open that movie's page, then they see their review with the "Hidden by moderator" notice and other visitors do not see it.
  - Given that author, when they submit another review for the same movie, then `409 Conflict` is returned.
  - Given that author, when they edit the hidden review, then `409 Conflict` is returned and it is unchanged; when they delete it, then it is removed and a new review for that movie can be submitted.
- **Priority:** Must
- **Status:** Approved

### FR-027: Record an audit entry for each admin action
- **Links:** PRD-010
- **Description:** The system shall record one append-only audit entry for each successful administrative state change.
- **Inputs / Outputs:** Actions `ADMIN_BOOTSTRAPPED`, `USER_SUSPENDED`, `USER_REACTIVATED`, `REVIEW_HIDDEN`, `REVIEW_RESTORED`, `MOVIE_CREATED`, `MOVIE_UPDATED`, `MOVIE_PUBLISHED`, `MOVIE_ARCHIVED`, `MOVIE_RESTORED`, `MOVIE_DELETED`; entry fields `id`, `actorId` (empty for the system actor), `action`, `targetType` (`USER | REVIEW | MOVIE`), `targetId`, `reason` (empty for `ADMIN_BOOTSTRAPPED`; optional for `MOVIE_CREATED` and `MOVIE_UPDATED`; required otherwise), `before`/`after` status, `changedFields` (for `MOVIE_UPDATED` only: the names of the changed fields, never their values), `createdAt`.
- **Business rules / validation:** The entry is written together with the change it records; if either fails, neither is saved. No email, display name, review text, catalogue field contents, or other personal data is copied into the entry; only actor and target IDs. *(Amended 2026-12-08, OQ-FRD-025; re-verification pending under SPEC-007.)* The application offers no way to update or delete entries. Entries are kept indefinitely for MVP. Rejected requests (`400`/`403`/`404`/`409`) create no entry (OQ-FRD-018).
- **Errors:** If the entry cannot be saved, the admin action fails with a safe `500` error and no change is kept.
- **Acceptance criteria:**
  - Given each of the five actions succeeds, when the audit log is read, then exactly one matching entry exists with the correct actor, target, reason, and before/after status.
  - Given saving the audit entry fails, when an administrator suspends a user, then the user's status is unchanged.
  - Given any audit entry, when it is inspected, then it contains no email address, display name, or review text.
- **Priority:** Must
- **Status:** Approved

### FR-028: View the audit log
- **Links:** PRD-010
- **Description:** The system shall return a paginated, read-only list of audit entries to an administrator, optionally filtered by action, target, and actor.
- **Inputs / Outputs:** Optional `action`, optional `targetType` with optional `targetId`, optional `actorId`, `page` (`>= 1`) and `size` (`1–50`, default `20`), matching the existing watchlist paging convention; page of FR-027 entries, newest first.
- **Business rules / validation:** Read-only: there is no create, update, or delete endpoint for audit entries. Filters accept the `MOVIE_*` actions and target type `MOVIE`; entries include `changedFields`. *(Amended 2026-12-08, OQ-FRD-025; re-verification pending under SPEC-007.)*
- **Errors:** `400 Bad Request` for unknown filter values, malformed IDs, or paging outside the bounds; FR-016 errors.
- **Acceptance criteria:**
  - Given entries for several actions, when an administrator filters `action=REVIEW_HIDDEN`, then only those entries are returned, newest first.
  - Given an administrator, when they send `PUT`, `PATCH`, or `DELETE` to an audit entry path, then the request is refused and the entry is unchanged.
- **Priority:** Must
- **Status:** Approved

### FR-029: Show a public help page
- **Links:** PRD-011
- **Description:** The system shall provide a static public help page at `/help` covering accounts and sign-in, watchlists, reviews (including the "Hidden by moderator" notice), where movie data comes from with TMDB attribution, and the fact that the site does not stream movies.
- **Inputs / Outputs:** Page request; static content.
- **Business rules / validation:** No form, no data collection, no sign-in required. Linked from the site footer (PD-026).
- **Errors:** None beyond standard not-found handling.
- **Acceptance criteria:**
  - Given an anonymous visitor, when they follow the footer "Help" link, then `/help` shows the five topics above.
  - Given the help page, when it is inspected, then it contains no form fields.
- **Priority:** Could
- **Status:** Verified

> **Increment E — Admin Movie Catalogue (`CHORE-021`, PD-027–PD-043).** FR-030–FR-043 and NFR-007 were approved by the owner on 2026-12-08. A *catalogue entry* is a movie record owned by VH Movie, identified by its own ID and never by a TMDB ID (PD-029). TMDB movies stay read-only (PD-028). All catalogue admin endpoints are admin endpoints in the sense of FR-016 (`401` anonymous, `403` non-administrator or missing/invalid CSRF token on writes).

### FR-030: Create a catalogue entry
- **Links:** PRD-012
- **Description:** The system shall let an administrator create a catalogue entry, which starts with status `DRAFT`.
- **Inputs / Outputs:** `title` (required, trimmed, `1–300` characters), `overview` (optional, trimmed, `≤ 2000`), `releaseDate` (optional calendar date), `runtimeMinutes` (optional, `1–999`), `genres` (optional, `0–5` distinct names from the fixed VH Movie genre list, PD-036), optional trailer link (FR-034); the created entry with its ID, status `DRAFT`, version, `createdAt`, and `updatedAt`.
- **Business rules / validation:** Artwork is attached separately (FR-033). Titles do not have to be unique (OQ-FRD-028). A successful create records one `MOVIE_CREATED` audit entry (FR-027 as amended by OQ-FRD-025); a reason is optional. A `DRAFT` entry is never shown to visitors (FR-037).
- **Errors:** `400 VALIDATION_ERROR` with field errors; FR-016 errors.
- **Acceptance criteria:**
  - Given an administrator and a valid title, when they create an entry, then `201` is returned with status `DRAFT` and exactly one `MOVIE_CREATED` audit entry exists for it.
  - Given a blank title, a 301-character title, `runtimeMinutes: 0`, six genres, or a genre not on the list, when an entry is created, then `400` is returned and nothing is saved.
  - Given a newly created entry, when a visitor opens its public page, then `404` is returned.
- **Priority:** Must
- **Status:** Approved

### FR-031: List and search catalogue entries for administrators
- **Links:** PRD-012
- **Description:** The system shall return a paginated list of catalogue entries in every status to an administrator, optionally filtered by title text and status.
- **Inputs / Outputs:** Optional `q` (trimmed, `≤ 100` characters, case-insensitive match anywhere in the title), optional `status` (`DRAFT | PUBLISHED | ARCHIVED`), `page` (`≥ 1`) and `size` (`1–50`, default `20`); page of `id`, `title`, `status`, `releaseDate`, whether a poster is attached, `updatedAt`, ordered most recently updated first.
- **Business rules / validation:** `%` and `_` in `q` match literally. TMDB movies are never included.
- **Errors:** `400` for invalid paging, status, or a `q` longer than 100 characters; FR-016 errors.
- **Acceptance criteria:**
  - Given entries "Night Shift" (`DRAFT`), "Night Owl" (`PUBLISHED`), and "Day One" (`ARCHIVED`), when an administrator searches `q=night`, then exactly the two "Night" entries are returned.
  - Given the same entries, when an administrator filters `status=ARCHIVED`, then only "Day One" is returned.
  - Given an entry titled "100% Real", when an administrator searches `q=%`, then only that entry is returned.
  - Given `size=51`, when the list is requested, then `400` is returned.
- **Priority:** Must
- **Status:** Approved

### FR-032: Edit a catalogue entry's details
- **Links:** PRD-012
- **Description:** The system shall let an administrator change the title, overview, release date, runtime, and genres of a catalogue entry in any status.
- **Inputs / Outputs:** Entry ID, the fields of FR-030, and the version the administrator last read; the updated entry with its new version.
- **Business rules / validation:** Same field rules as FR-030. If the entry was changed after the version the administrator read, the edit is refused and nothing is saved (PD-041). Changes to a `PUBLISHED` entry are shown to visitors from the next request. A successful edit records one `MOVIE_UPDATED` audit entry listing the names of the changed fields only (PD-040). An edit that changes no field returns the entry unchanged and records no audit entry (OQ-FRD-029).
- **Errors:** `400 VALIDATION_ERROR`; `404` for an unknown entry; `409` when the version is outdated; FR-016 errors.
- **Acceptance criteria:**
  - Given an entry at its current version, when an administrator changes its title and runtime, then `200` is returned with the new values and one `MOVIE_UPDATED` audit entry lists exactly `title` and `runtimeMinutes`.
  - Given an entry that another administrator edited after it was read, when the first administrator saves, then `409` is returned and the other administrator's change is kept.
  - Given an unknown entry ID, when an edit is sent, then `404` is returned.
- **Priority:** Must
- **Status:** Approved

### FR-033: Upload artwork for a catalogue entry
- **Links:** PRD-012
- **Description:** The system shall let an administrator upload a poster image or a backdrop image for a catalogue entry, replacing any existing image of the same kind.
- **Inputs / Outputs:** Entry ID, image kind (`POSTER | BACKDROP`), one image file, a rights confirmation that must be `true`, an optional credit line (trimmed, `≤ 200` characters); the updated entry showing which images are attached and their credit lines.
- **Business rules / validation:** The file must pass every NFR-007 check. The stored image is the server's re-encoded copy without metadata (PD-033). The replaced image is no longer served. An administrator may also remove a backdrop; removing the poster of a `PUBLISHED` entry is refused because a published entry needs a poster (PD-035). Each successful change records one `MOVIE_UPDATED` audit entry naming the changed image field. The backend never downloads an image from a URL (PD-032).
- **Errors:** NFR-007 errors (`413`, `415`, `400`); `400` when the rights confirmation is missing or false; `404` for an unknown entry; `409` when removing the poster of a published entry; FR-016 errors.
- **Acceptance criteria:**
  - Given a 2 MB JPEG of 1200×1800 px containing GPS metadata and a rights confirmation, when an administrator uploads it as the poster, then `200` is returned and the served poster contains no GPS or other metadata.
  - Given the same file without the rights confirmation, when it is uploaded, then `400` is returned and no image is attached.
  - Given a `PUBLISHED` entry, when an administrator removes its poster, then `409` is returned and the poster is still served.
- **Priority:** Must
- **Status:** Approved

### FR-034: Attach a trailer link to a catalogue entry
- **Links:** PRD-012
- **Description:** The system shall let an administrator set or clear one YouTube trailer link for a catalogue entry.
- **Inputs / Outputs:** Entry ID and a trailer URL, or an empty value to clear it; the updated entry with its YouTube video key.
- **Business rules / validation:** Only `https` YouTube video links are accepted (`youtube.com/watch?v=…`, `youtu.be/…`, `youtube.com/embed/…`, including the `www.` and `m.` hosts). Only the validated 11-character video key is stored. The backend never requests the URL (PD-034). Visitors watch it with the same privacy-enhanced embed as TMDB trailers. A change records one `MOVIE_UPDATED` audit entry naming the trailer field.
- **Errors:** `400 VALIDATION_ERROR` for any other URL, scheme, or host; FR-016 errors.
- **Acceptance criteria:**
  - Given `https://youtu.be/dQw4w9WgXcQ`, when it is set as the trailer, then `200` is returned and the stored key is `dQw4w9WgXcQ`.
  - Given a Vimeo link, an `http://` link, a `javascript:` URL, or `https://youtube.com.evil.example/watch?v=dQw4w9WgXcQ`, when it is set as the trailer, then `400` is returned and the trailer is unchanged.
  - Given an entry with a trailer, when an empty value is sent, then the trailer is removed.
- **Priority:** Must
- **Status:** Approved

### FR-035: Change a catalogue entry's publication status
- **Links:** PRD-013
- **Description:** The system shall let an administrator publish a draft, archive a published entry, or publish an archived entry again.
- **Inputs / Outputs:** Entry ID, target status (`PUBLISHED | ARCHIVED`), a reason (trimmed, `1–500` characters), and the version last read; the updated entry.
- **Business rules / validation:** Allowed changes: `DRAFT → PUBLISHED` (publish), `PUBLISHED → ARCHIVED` (archive), `ARCHIVED → PUBLISHED` (restore) (PD-037). Publishing or restoring requires a title and a poster. Each successful change records one audit entry (`MOVIE_PUBLISHED`, `MOVIE_ARCHIVED`, or `MOVIE_RESTORED`) with the reason and the status before and after (PD-040). The effects of archiving on watchlists and reviews are in FR-042.
- **Errors:** `400` for a blank reason or one longer than 500 characters; `404` for an unknown entry; `409` for an unchanged status, a change not listed above (for example `DRAFT → ARCHIVED`), a missing poster, or an outdated version; FR-016 errors.
- **Acceptance criteria:**
  - Given a `DRAFT` entry with a title and poster, when an administrator publishes it with a reason, then `200` is returned, its public page is available, and one `MOVIE_PUBLISHED` entry records `DRAFT → PUBLISHED` and the reason.
  - Given a `DRAFT` entry without a poster, when it is published, then `409` is returned and it stays `DRAFT`.
  - Given a `PUBLISHED` entry, when it is archived and later restored, each with a reason, then its public page returns `404` while archived and is available again after the restore, with one `MOVIE_ARCHIVED` and one `MOVIE_RESTORED` entry.
  - Given a `DRAFT` entry, when an administrator archives it, then `409` is returned.
- **Priority:** Must
- **Status:** Approved

### FR-036: Permanently delete a never-published draft
- **Links:** PRD-013
- **Description:** The system shall let an administrator permanently delete a catalogue entry that is a draft and has never been published.
- **Inputs / Outputs:** Entry ID and a reason (trimmed, `1–500` characters); `204 No Content`.
- **Business rules / validation:** An entry that has ever been published can only be archived (PD-038). Deleting removes the entry and its images. One `MOVIE_DELETED` audit entry with the reason is recorded and stays after the entry is gone. The UI asks for confirmation first (NFR-006 as amended by OQ-FRD-026).
- **Errors:** `400` for a missing or invalid reason; `404` for an unknown entry; `409` for an entry that is not a never-published draft; FR-016 errors.
- **Acceptance criteria:**
  - Given a never-published `DRAFT` entry, when an administrator deletes it with a reason, then `204` is returned, the entry and its images no longer exist, and one `MOVIE_DELETED` audit entry remains.
  - Given a `DRAFT` entry that was published and later archived, or a `PUBLISHED` entry, when it is deleted, then `409` is returned and nothing changes.
- **Priority:** Must
- **Status:** Approved

### FR-037: Show a published catalogue entry's public page
- **Links:** PRD-014
- **Description:** The system shall show any visitor a detail page for a `PUBLISHED` catalogue entry, addressed by the entry's own ID.
- **Inputs / Outputs:** Entry ID; title, overview, release date, runtime, genres, poster and backdrop with their credit lines, the trailer when set, and the label "Added by VH Movie".
- **Business rules / validation:** The page is separate from TMDB movie pages (PD-029) and shows no TMDB rating, cast, or TMDB-sourced data. A `DRAFT` or `ARCHIVED` entry, an unknown ID, and a malformed ID all give the same not-found response, so a visitor cannot tell them apart. Text is shown as plain text.
- **Errors:** `404` as above.
- **Acceptance criteria:**
  - Given a `PUBLISHED` entry, when a visitor opens its page, then its details, poster, trailer, and the "Added by VH Movie" label are shown.
  - Given a `DRAFT` entry, an `ARCHIVED` entry, an unknown ID, and the ID `abc`, when a visitor requests each, then each returns the same `404` response.
- **Priority:** Must
- **Status:** Approved

### FR-038: Show published catalogue entries on the home page
- **Links:** PRD-014
- **Description:** The system shall show a "From VH Movie" section of `PUBLISHED` catalogue entries on the home page.
- **Inputs / Outputs:** None; up to 20 entries, most recently published first (OQ-FRD-030), each linking to its FR-037 page.
- **Business rules / validation:** The section is left out when there are no published entries. It does not change the four TMDB collections (FR-001), and a TMDB failure does not hide it.
- **Errors:** If the entries cannot be loaded, the section shows an error state with a retry; the rest of the page still works.
- **Acceptance criteria:**
  - Given 2 published entries and 1 draft, when a visitor opens the home page, then the "From VH Movie" section shows exactly the 2 published entries, newest published first.
  - Given no published entries, when the home page loads, then no "From VH Movie" section is shown.
- **Priority:** Must
- **Status:** Approved

### FR-039: Show matching catalogue entries in search results
- **Links:** PRD-014
- **Description:** The system shall show `PUBLISHED` catalogue entries whose title contains the search query in a separate "From VH Movie" block above the TMDB search results.
- **Inputs / Outputs:** The FR-002 query and optional year; up to 10 matching entries (OQ-FRD-030), most recently published first.
- **Business rules / validation:** Case-insensitive, literal match anywhere in the title. When a year is given, only entries released in that year match; entries without a release date then do not match (OQ-FRD-032). The TMDB results and their pagination are unchanged (FR-002). The block is left out when nothing matches.
- **Errors:** FR-002 validation errors. A failure of either source does not hide the other.
- **Acceptance criteria:**
  - Given a published entry "Night Owl", a draft "Night Shift", and an archived "Nightfall", when a visitor searches "night", then the "From VH Movie" block shows only "Night Owl" above the TMDB results.
  - Given no matching published entry, when a visitor searches, then no "From VH Movie" block is shown and TMDB results display as before.
- **Priority:** Must
- **Status:** Approved

### FR-040: Save a published catalogue entry to a watchlist
- **Links:** PRD-015, PRD-005
- **Description:** The system shall let an authenticated user add a `PUBLISHED` catalogue entry to their own watchlist, list it, and remove it, under the same rules as TMDB movies (FR-007–FR-009 as amended by OQ-FRD-022).
- **Inputs / Outputs:** Authenticated principal and the entry ID; the watchlist item, which shows the entry's current title, poster, and release year.
- **Business rules / validation:** The same entry cannot be saved twice by the same user. Only `PUBLISHED` entries can be added. No snapshot is needed because the data is application-owned. Archived entries are handled by FR-042.
- **Errors:** `401` anonymous; `404` for a draft, archived, or unknown entry; `409` when already saved.
- **Acceptance criteria:**
  - Given a signed-in user and a published entry, when they add it, then it appears in their watchlist with its current title and poster, and adding it again returns `409`.
  - Given a draft entry, when a user tries to add it, then `404` is returned.
  - Given a saved entry, when the user removes it, then it no longer appears in their watchlist.
- **Priority:** Must
- **Status:** Approved

### FR-041: Review a published catalogue entry
- **Links:** PRD-015, PRD-006
- **Description:** The system shall let users submit, read, edit, and delete reviews of a `PUBLISHED` catalogue entry under the same rules as reviews of TMDB movies, including moderation (FR-010, FR-011, FR-013, FR-022–FR-026 as amended by OQ-FRD-023).
- **Inputs / Outputs:** As FR-010 and FR-013, with the entry ID in place of the TMDB movie ID.
- **Business rules / validation:** One review per user per entry. Hidden reviews and the author's own hidden review behave as in FR-025 and FR-026. Administrators can filter the moderation list by entry and open the entry's page from it. Reviews of archived entries are handled by FR-042.
- **Errors:** As FR-010 and FR-013; `404` for submitting to a draft, archived, or unknown entry.
- **Acceptance criteria:**
  - Given a published entry, when a signed-in user submits a 4-star review, then it appears on the entry's page and the summary shows `averageRating: 4.0`, `reviewCount: 1`.
  - Given that review hidden by an administrator, when an anonymous visitor reads the entry's reviews, then the list is empty and `reviewCount` is `0`.
  - Given a draft entry, when a user submits a review, then `404` is returned.
- **Priority:** Must
- **Status:** Approved

### FR-042: Withhold watchlist items and reviews of archived entries
- **Links:** PRD-013, PRD-015
- **Description:** The system shall keep, but not show to users or visitors, the watchlist items and reviews of a catalogue entry while it is `ARCHIVED`.
- **Inputs / Outputs:** None beyond FR-008, FR-013, and FR-041.
- **Business rules / validation:** While archived, the entry is left out of every user's watchlist list, its reviews are not returned publicly, and adding it to a watchlist or reviewing it returns `404`. Nothing is deleted. When the entry is published again, its watchlist items and reviews return unchanged (PD-037). Administrators still see these reviews in the moderation list (OQ-FRD-031).
- **Errors:** None beyond those listed.
- **Acceptance criteria:**
  - Given a user who saved and reviewed a published entry, when the entry is archived, then it is not in their watchlist and its reviews are not returned, and both rows still exist.
  - Given that archived entry, when it is published again, then the watchlist item and review are shown again unchanged.
- **Priority:** Must
- **Status:** Approved

### FR-043: Serve catalogue artwork
- **Links:** PRD-014, PRD-012
- **Description:** The system shall serve the stored poster and backdrop images of catalogue entries to visitors for `PUBLISHED` entries and to administrators for entries in any status.
- **Inputs / Outputs:** Image reference; the image bytes with the content type of the stored format.
- **Business rules / validation:** Images of `DRAFT` or `ARCHIVED` entries are not served to anyone who is not an administrator. Response headers follow NFR-007. Images are served from VH Movie's own origin; no third-party image host is involved (PD-032).
- **Errors:** `404` for an unknown image, a replaced image, or an image the requester may not see.
- **Acceptance criteria:**
  - Given a published entry's poster, when a visitor requests it, then `200` is returned with the stored content type and `X-Content-Type-Options: nosniff`.
  - Given a draft entry's poster, when a visitor requests it, then `404` is returned; when an administrator requests it, then `200` is returned.
- **Priority:** Must
- **Status:** Approved

## 2. Non-Functional Requirements

### NFR-001: Protect credentials, secrets, and cookie sessions
- **Links:** PRD-004
- **Category:** Security
- **Requirement:** Passwords shall be stored only as adaptive hashes (BCrypt/Argon2id). Access and refresh tokens shall be transmitted exclusively via `HttpOnly`, `Secure` (in HTTPS environments), `SameSite`-configured cookies, with CSRF protection on cookie-authenticated state-changing requests. TMDB credentials, JWT signing secrets, and database credentials shall never be committed or exposed in browser-delivered code or logs.
- **How verified:** Inspect built frontend assets and configuration; automated Spring Security/CSRF/cookie integration tests; secret scan.
- **Status:** Verified

### NFR-002: Enforce authorization and ownership for private data
- **Links:** PRD-004, PRD-005, PRD-006
- **Category:** Security
- **Requirement:** Every watchlist read/write operation and review write/edit/delete operation shall enforce authentication and ownership on the backend (`ROLE_USER` / `ROLE_ADMIN`). Authorization uses the user's currently stored role and status, not only token claims, and admin operations require `ROLE_ADMIN`. *(Amended 2026-12-08, OQ-FRD-013; re-verified under SPEC-006 on 2026-12-08.)*
- **How verified:** Integration tests for anonymous (`401`), owner (`200`/`201`/`204`), and non-owner (`403`/`404`) requests.
- **Status:** Verified

### NFR-003: Handle external API failure safely and respect TMDB caching rules
- **Links:** PRD-001, PRD-002, PRD-003
- **Category:** Reliability
- **Requirement:** TMDB calls shall enforce explicit connect/read timeouts, bounded short-TTL server-side caching, and error mapping so timeouts, rate limits (`429`), unavailable responses, malformed data, and missing optional fields never expose stack traces or secrets to users.
- **How verified:** WireMock/MockWebServer integration tests for timeout, HTTP 429/5xx, malformed JSON, and partial fields.
- **Status:** Verified

### NFR-004: Support responsive, accessible UI and TMDB attribution
- **Links:** PRD-001, PRD-002, PRD-003, PRD-004, PRD-005, PRD-006
- **Category:** Accessibility & Compliance
- **Requirement:** Core journeys shall work across mobile (`375px`), tablet (`768px`), and desktop (`1280px+`) viewports; interactive controls shall be keyboard operable with visible focus states and accessible names; TMDB attribution notice and logo/credit rules shall be rendered cleanly without claiming TMDB endorsement.
- **How verified:** Playwright viewport tests and keyboard/accessibility checklist review.
- **Status:** Verified

### NFR-005: Maintain automated test coverage of critical behaviour
- **Links:** PRD-001, PRD-002, PRD-003, PRD-004, PRD-005, PRD-006
- **Category:** Testability
- **Requirement:** Each approved Must-priority functional requirement (`FR-001`–`FR-015`) shall have automated tests covering its primary success path and relevant validation/authorization/failure paths.
- **How verified:** Test plan execution (`JUnit 5`, `Spring Boot Test` + `Testcontainers`, `Vitest`, `Playwright`) and `docs/verify/` reports linked to FR/NFR IDs.
- **Status:** Verified

### NFR-006: Support responsive, accessible admin portal screens
- **Links:** PRD-007, PRD-008, PRD-009, PRD-010, PRD-011, PRD-012, PRD-013
- **Category:** Accessibility & Usability
- **Requirement:** Admin portal screens and the help page shall work at `375px`, `768px`, and `1280px+` without the page scrolling sideways (wide tables may scroll inside their own container). Every control shall be keyboard operable with a visible focus state and an accessible name. Every admin data view shall show loading, empty, and error states, and the error state shall offer a retry. Suspend, reactivate, hide, restore, publish, archive, catalogue restore, and permanent delete shall each require a confirmation step that collects the reason and can be cancelled by keyboard. Admin portal screens include the catalogue list, create/edit form, artwork upload, and status screens. The artwork upload control shall be keyboard operable, state the allowed types, size, and dimensions before upload, and announce validation errors to screen readers. Visitors and non-administrators who open `/admin` shall see an access-denied or sign-in screen with no admin data (the backend still enforces access, FR-016). *(Amended 2026-12-08, OQ-FRD-026; re-verification pending under SPEC-007.)*
- **How verified:** Playwright viewport and keyboard tests and a keyboard/accessibility checklist review, as for NFR-004.
- **Status:** Approved

### NFR-007: Accept only safe catalogue artwork and trailer links
- **Links:** PRD-012, PRD-014
- **Category:** Security
- **Requirement:** An uploaded catalogue image shall be accepted only when all of these hold:
  - its first bytes match the JPEG, PNG, or WebP file signature and agree with the declared content type (SVG, GIF, and every other format are refused);
  - it is at most `5 MB` (5,242,880 bytes);
  - its width and height, read from the file header before the image is decoded, are each between `1` and `4096` pixels (PD-033);
  - it decodes without error.

  An accepted image shall be stored only as the server's re-encoded copy, with no EXIF, XMP, ICC-embedded text, comments, or other metadata. Catalogue images shall be served with their stored content type, `X-Content-Type-Options: nosniff`, and a `Content-Disposition` that is not an attachment download. The original file name is not used in storage or responses. The backend shall never fetch an image or trailer URL supplied by a user; trailer links are accepted only under the FR-034 rules. Catalogue text fields are returned as data and shown as plain text, never as HTML. Upload requests shall be limited to administrators (FR-016) and refused before full processing when the request body exceeds the size limit.
- **Errors:** `413` for a file over `5 MB`; `415` for a file whose signature is not JPEG, PNG, or WebP or does not match its declared type; `400` for dimensions over `4096` px, zero dimensions, or a file that fails to decode. No partial image is stored after any error.
- **Acceptance criteria:**
  - Given a 5,242,881-byte JPEG, when it is uploaded, then `413` is returned and no image is stored.
  - Given an SVG file, or a PNG renamed and declared as `image/jpeg`, or an HTML file declared as `image/png`, when each is uploaded, then `415` is returned.
  - Given a PNG whose header declares 4097×100 px, when it is uploaded, then `400` is returned without the image being decoded.
  - Given a 4096×4096 px PNG under 5 MB, when it is uploaded, then it is accepted.
  - Given a truncated JPEG with a valid signature, when it is uploaded, then `400` is returned.
  - Given an accepted JPEG that contained EXIF GPS data, when the served image is inspected, then it contains no EXIF, XMP, or comment metadata.
- **How verified:** Backend integration tests with crafted image fixtures (oversized, mismatched signature, oversized header dimensions, truncated, metadata-bearing); response-header assertions; code review confirming no outbound HTTP call takes a user-supplied URL.
- **Status:** Approved

## 3. Data Requirements

Application-owned tables in PostgreSQL (managed via Flyway migrations):
- `users`: `id` (UUID PK), `email` (normalized unique), `display_name`, `password_hash`, `role` (`USER` | `ADMIN`, default `USER`), `status` (`ACTIVE` | `SUSPENDED`), `created_at`, `updated_at`.
- `refresh_tokens`: `id` (UUID PK), `user_id` (FK -> `users.id`), `token_hash` (unique SHA-256 hash), `family_id` (UUID for rotation/reuse detection), `expires_at`, `revoked_at`, `created_at`.
- `watchlist_items`: `id` (UUID PK), `user_id` (FK -> `users.id`), `tmdb_movie_id` (BIGINT), `movie_title` (snapshot), `poster_path` (nullable snapshot), `release_year` (nullable snapshot), `created_at`; unique `(user_id, tmdb_movie_id)`.
- `reviews`: `id` (UUID PK), `user_id` (FK -> `users.id`), `tmdb_movie_id` (BIGINT), `rating` (SMALLINT `1–5`), `content` (nullable TEXT, max 2000 chars), `created_at`, `updated_at`; unique `(user_id, tmdb_movie_id)`.

Do not store raw passwords, raw refresh tokens, or TMDB secrets in application tables.

**Increment D additions (OQ-FRD-015, approved 2026-12-08; design in SPEC-006):**
- `reviews`: add review visibility (`VISIBLE` | `HIDDEN`, default `VISIBLE`), when it was hidden, and which administrator hid it.
- New append-only admin audit table holding the FR-027 fields; personal data limited to actor and target IDs.
- Delivered as Flyway `V5` (PD-022). The future TMDB retention migration takes the next free number.

**Increment E additions (OQ-FRD-027, approved 2026-12-08; design in SPEC-007):**
- New catalogue entry table: own UUID ID, title, overview, release date, runtime, genres (from the fixed VH Movie list), YouTube trailer key, status (`DRAFT` | `PUBLISHED` | `ARCHIVED`), whether it was ever published, first-published time, version for edit checks, created/updated times and administrator IDs.
- New catalogue image storage: re-encoded image bytes, kind (`POSTER` | `BACKDROP`), content type, width, height, byte size, rights confirmation, optional credit line; no original file name.
- `watchlist_items` and `reviews`: each row refers to exactly one movie — either a TMDB movie ID (`> 0`) or a catalogue entry ID — with one-per-user uniqueness for each kind.
- Admin audit table: add the six `MOVIE_*` actions and target type `MOVIE`; reason optional only for `ADMIN_BOOTSTRAPPED`, `MOVIE_CREATED`, `MOVIE_UPDATED`; store the names of changed fields for `MOVIE_UPDATED`.
- Delivered as Flyway `V6` (PD-027). The planned TMDB retention migration moves to `V7`.

## 4. Integrations

- **TMDB API:** Movie collections (`trending`, `popular`, `top_rated`, `upcoming`), search, discover/filter/sort, genres, movie details, credits/cast, and videos/trailers. Backend-only credential handling; short-TTL server-side cache; explicit timeouts; TMDB attribution in UI footer.
- **Frontend/backend REST API:** JSON API under `/api/v1` with OpenAPI documentation, consistent error envelope, HttpOnly Secure cookie auth, and CSRF protection.
- **PostgreSQL:** User, refresh token, watchlist (with minimal display snapshots), and review persistence via Spring Data JPA + Flyway.

## 5. Open Questions / Change Requests

- [x] OQ-FRD-001: Confirm the rating scale before implementing reviews. *(Resolved: 1–5 star integer scale.)*
- [x] OQ-FRD-002: Decide JWT storage/session design. *(Resolved: HttpOnly Secure cookies + short-lived JWT access + DB-backed rotating refresh tokens + CSRF protection.)*
- [x] OQ-FRD-003: Decide whether a user may submit one review per movie and whether edits are allowed. *(Resolved: One review per user per movie; edits allowed by owner; delete also supported in FR-011—confirm if delete should stay.)*
- [x] OQ-FRD-004: Decide whether movie metadata is cached in PostgreSQL or fetched on demand. *(Resolved: Short-TTL server-side caching + minimal watchlist display snapshots, following TMDB terms & attribution.)*
- [x] OQ-FRD-005: Decide exact TMDB endpoints/collections and image attribution display. *(Resolved: Trending, Popular, Top Rated, Upcoming + Search + Discover/Genres + Details/Cast/Videos; footer attribution.)*
- [x] OQ-FRD-006: Decide whether reviews need admin moderation/reporting in MVP. *(Resolved: Deferred post-MVP; keep architecture ready for future admin role.)*
- [x] OQ-FRD-007: Confirm whether review **deletion** (`DELETE /reviews/{reviewId}` in `FR-011`) should remain enabled for review owners alongside editing. *(Resolved: Approved YES; owners can edit and delete their own reviews with backend ownership enforcement.)*
- [x] OQ-FRD-008: Confirm cross-origin cookie architecture between Vercel and Railway: route `/api/v1/*` through a Next.js rewrite/BFF on the Vercel origin (recommended for `SameSite=Lax` + simpler CSRF) or direct browser-to-Railway calls (`SameSite=None; Secure` + CORS + CSRF header). *(Resolved: Approved Next.js `/api/v1/*` proxy/rewrite to Railway; HttpOnly, Secure, SameSite=Lax cookies + CSRF protection; portable for VPS.)*
- [x] OQ-FRD-009 (`CHORE-012`, owner decision D-1): Which TMDB attribution wording applies? *(Resolved 2026-12-07 by the project owner: adopt the TMDB API Terms §3 wording "This website uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB." SPEC-001 updated; NFR-004 text unchanged.)*
- [ ] OQ-FRD-010 (`CHORE-013`, owner decision D-2): Change request — add a dedicated `/credits` page (official TMDB logo, attribution wording, link to TMDB) and a global footer "Credits" link. Owner authorized raising the CR; **proposed NFR-004 / SPEC-001 amendments and test cases await owner approval** in `docs/compliance/CR-OQ-FRD-010-credits-page.md`. Not implemented.
- [ ] OQ-FRD-011 (`CHORE-014`, owner decision D-3): TMDB API Terms §1.C prohibits caching TMDB information for longer than 6 months. Audit and retention/refresh proposal in `docs/compliance/TMDB-DATA-RETENTION-PROPOSAL.md`; written clarification from TMDB pending (draft in `docs/compliance/TMDB-CLARIFICATION-REQUEST-DRAFT.md`). Awaiting owner choice of option. Not implemented.
- [ ] OQ-FRD-012 (`CHORE-015`, owner decision D-4): Confirm whether VH Movie's (formerly CineVault) intended use is "commercial use" under TMDB API Terms §2. Questions in `docs/compliance/TMDB-COMMERCIAL-USE-QUESTIONS.md`. No commercial authorization is assumed.
- [x] OQ-FRD-013 (`CHORE-018`, change request, PD-019): FR-005, FR-014, NFR-002 — make suspension and role changes take effect immediately site-wide (FR-020, FR-021). Proposed amendments on approval: FR-005 business rules add "An account whose status is not `ACTIVE` is refused with the same generic `401`" (already the case in code); FR-014 business rules add "Refresh is refused with `401` and cookies cleared when the user is not `ACTIVE`" (already the case in code); NFR-002 requirement adds "Authorization uses the user's currently stored role and status, not only token claims, and admin operations require `ROLE_ADMIN`". These requirements stay `Verified` until the amendment is approved, then are re-verified. *(Resolved 2026-12-08 by the owner: Approved; amendments applied to FR-005, FR-014, NFR-002.)*
- [x] OQ-FRD-014 (`CHORE-018`, change request, PD-020): FR-013 — public review lists and the rating summary exclude hidden reviews (FR-025); the author still receives their own hidden review (FR-026). FR-010's text is unchanged; its uniqueness rule counts hidden reviews. FR-013 stays `Verified` until approved, then is re-verified. *(Resolved 2026-12-08 by the owner: Approved; amendment applied to FR-013.)*
- [x] OQ-FRD-015 (`CHORE-018`, change request, PD-021/PD-022): Section 3 Data Requirements — add review visibility fields and the admin audit table (Draft block in §3), delivered as Flyway `V5`. The retention plan in `docs/compliance/` now uses the next free number. *(Resolved 2026-12-08 by the owner: Approved; §3 block updated.)*
- [x] OQ-FRD-016 (`CHORE-018`, open question): May an administrator suspend another `ADMIN` account? *Proposed default: No — `409 Conflict`; with no promote/demote feature (PD-018), admin accounts are managed outside the portal.* *(Resolved 2026-12-08 by the owner: Approved default: No, `409 Conflict`.)*
- [x] OQ-FRD-017 (`CHORE-018`, open question): May an author edit or delete their own hidden review (FR-011)? *Proposed default: edit refused with `409 Conflict` (content cannot change while hidden); delete allowed (users may remove their own content), after which a new review may be submitted and can be moderated again.* *(Resolved 2026-12-08 by the owner: Approved default: edit refused with `409`; delete allowed; then a new review may be submitted. Applied to FR-011 and FR-026.)*
- [x] OQ-FRD-018 (`CHORE-018`, open question): Response for no-op or self-targeted admin actions, and whether refused attempts are audited. *Proposed default: `409 Conflict` for self-change, unchanged status, and hide/restore of an already hidden/visible review; only successful changes are audited.* *(Resolved 2026-12-08 by the owner: Approved default: `409 Conflict`; only successful changes are audited.)*
- [x] OQ-FRD-019 (`CHORE-018`, open question): Is the moderation reason shown to the review author? *Proposed default: No; the author sees only "Hidden by moderator". The reason stays in the audit log.* *(Resolved 2026-12-08 by the owner: Approved default: No; author sees only "Hidden by moderator".)*
- [x] OQ-FRD-020 (`CHORE-018`, open question): What happens if `ADMIN_BOOTSTRAP_EMAIL` names a `SUSPENDED` account? *Proposed default: not promoted; warning logged without the email; startup continues.* *(Resolved 2026-12-08 by the owner: Approved default: not promoted; warning without the email; startup continues.)*
- [x] OQ-FRD-021 (`CHORE-018`, open question, PD-026): Confirm the static public `/help` page (PRD-011, FR-029, `Could`) is in Increment D. The owner's answer kept a line marked optional. If not confirmed, PRD-011 and FR-029 are marked `Withdrawn`. *(Resolved 2026-12-08 by the owner: Confirmed: `/help` is in Increment D.)*

**Increment E — Admin Movie Catalogue (`CHORE-021`).** Change requests OQ-FRD-022–OQ-FRD-027 and the proposed defaults of OQ-FRD-028–OQ-FRD-032 were approved by the owner on 2026-12-08 and applied. Each amended requirement is `Approved` until re-verified under SPEC-007.

- [x] OQ-FRD-022 (`CHORE-021`, change request, **approved 2026-12-08 and applied**, PD-030): **FR-007, FR-008, FR-009** — a watchlist item refers to either a TMDB movie or a `PUBLISHED` catalogue entry (FR-040). Proposed amendments:
  - FR-007 inputs: "`tmdbMovieId` (`> 0`) **or** a catalogue entry ID, exactly one"; business rules add "For a catalogue entry, the entry must be `PUBLISHED` (`404` otherwise) and no snapshot is stored; uniqueness applies per user per movie of either kind".
  - FR-008 outputs: each item says which kind of movie it is and carries its ID; items of `ARCHIVED` entries are left out (FR-042).
  - FR-009 inputs: "`tmdbMovieId` or a catalogue entry ID".
  The existing TMDB paths and payloads keep working unchanged.
- [x] OQ-FRD-023 (`CHORE-021`, change request, **approved 2026-12-08 and applied**, PD-030): **FR-010, FR-011, FR-013, FR-022, FR-025, FR-026** — a review refers to either a TMDB movie or a catalogue entry (FR-041). Proposed amendments:
  - FR-010 inputs: "`tmdbMovieId` **or** a catalogue entry ID"; business rules add "a catalogue entry must be `PUBLISHED` (`404` otherwise); uniqueness applies per user per movie of either kind".
  - FR-011: editing or deleting a review of an `ARCHIVED` entry by its author returns `404` while the entry is archived.
  - FR-013, FR-025, FR-026 inputs: "`tmdbMovieId` or a catalogue entry ID"; reviews of an `ARCHIVED` entry are not returned (FR-042).
  - FR-022 inputs add an optional catalogue entry filter; outputs say which kind of movie each review belongs to and carry its ID; the admin UI links to `/movies/custom/{id}` for catalogue entries. Reviews of archived entries are still listed (OQ-FRD-031).
- [x] OQ-FRD-024 (`CHORE-021`, change request, **approved 2026-12-08 and applied**, PD-039): **FR-018** outputs add `publishedMovies`, `draftMovies`, `archivedMovies`; the acceptance example gains "Given 2 published, 1 draft, and 1 archived catalogue entries … `publishedMovies: 2`, `draftMovies: 1`, `archivedMovies: 1`"; the empty-database case reports `0` for each.
- [x] OQ-FRD-025 (`CHORE-021`, change request, **approved 2026-12-08 and applied**, PD-040): **FR-027, FR-028** — FR-027 actions add `MOVIE_CREATED`, `MOVIE_UPDATED`, `MOVIE_PUBLISHED`, `MOVIE_ARCHIVED`, `MOVIE_RESTORED`, `MOVIE_DELETED`; `targetType` adds `MOVIE`; `reason` is empty only for `ADMIN_BOOTSTRAPPED` and may be empty for `MOVIE_CREATED` and `MOVIE_UPDATED`; a new optional field `changedFields` lists, for `MOVIE_UPDATED`, the names of changed fields (never their values). "No … review text, or other personal data is copied into the entry" is extended to "no catalogue field contents". FR-028 filters accept the new action and target values, and entries show `changedFields`.
- [x] OQ-FRD-026 (`CHORE-021`, change request, **approved 2026-12-08 and applied**, PD-042): **NFR-006** — "Admin portal screens" includes the catalogue list, create/edit form, artwork upload, and status screens. The sentence "Suspend, reactivate, hide, and restore shall each require a confirmation step that collects the reason and can be cancelled by keyboard" becomes "Suspend, reactivate, hide, restore, publish, archive, catalogue restore, and permanent delete shall each…". Add: "The artwork upload control shall be keyboard operable, state the allowed types, size, and dimensions before upload, and announce validation errors to screen readers." Links add PRD-012, PRD-013.
- [x] OQ-FRD-027 (`CHORE-021`, change request, **approved 2026-12-08 and applied**, PD-027/PD-029/PD-032): **Section 3 Data Requirements** — add the Draft "Increment E additions" block above, delivered as Flyway `V6`. On approval, `docs/compliance/` already names `V7` for the retention migration (updated by CHORE-021). **FR-003** is unchanged: its numeric TMDB route stays as is, and catalogue entries use their own route (FR-037).
- [x] OQ-FRD-028 (`CHORE-021`, open question, **proposed default approved 2026-12-08**): Must catalogue titles be unique? *Proposed default: No — different films can share a title; admins tell them apart by release date.*
- [x] OQ-FRD-029 (`CHORE-021`, open question, **proposed default approved 2026-12-08**): Does an edit that changes nothing create an audit entry? *Proposed default: No — it returns the entry unchanged, records no entry, and does not change the version (consistent with OQ-FRD-018, "only successful changes are audited").*
- [x] OQ-FRD-030 (`CHORE-021`, open question, **proposed default approved 2026-12-08**): How many entries do the homepage section and search block show? *Proposed default: up to 20 on the homepage and up to 10 in search, most recently published first; no pagination in this release.*
- [x] OQ-FRD-031 (`CHORE-021`, open question, **proposed default approved 2026-12-08**): Do administrators still see reviews of an archived entry in the moderation list? *Proposed default: Yes, so they can still hide or restore them; the list marks the entry as archived.*
- [x] OQ-FRD-032 (`CHORE-021`, open question, **proposed default approved 2026-12-08**): When a search includes a year, do catalogue entries without a release date match? *Proposed default: No — only entries released in that year match.*

## 6. Change Log

| Date | ID | Change | Approved by |
|------|----|--------|-------------|
| 2026-12-07 | FR-001–FR-011, NFR-001–NFR-005 | Initial functional and non-functional draft | Pending |
| 2026-12-07 | FR-001–FR-015, NFR-001–NFR-005 | Updated existing FRs/NFRs for owner decisions and added FR-012 (genre browse/filter/sort), FR-013 (public reviews), FR-014 (refresh session), FR-015 (current user profile); OQ-FRD-007 and OQ-FRD-008 resolved; approved for Phase 2 | Human project owner |
| 2026-12-07 | FR-001, FR-002, FR-003, FR-012 | Promoted to Verified with Phase 4–6 verification evidence (`TC-009`–`TC-020`) | Human project owner |
| 2026-12-07 | FR-004, FR-005, FR-006, FR-014, FR-015 | Promoted to Verified after live PostgreSQL 16 Testcontainers (`TC-002`, `AuthAndSessionIT`), backend security, Vitest, and Playwright E2E verification (`VERIFY-2026-12-07-phase7-auth.md`) | AI verifier (evidence-backed) |
| 2026-12-07 | FR-007, FR-008, FR-009 | Promoted to Verified after `WatchlistServiceUnitTest`, PostgreSQL 16 `WatchlistControllerIT` (`TC-034`–`TC-038`), Vitest (`WatchlistFlow.test.tsx`), and Playwright E2E (`TC-039`) | AI verifier (evidence-backed) |
| 2026-12-07 | FR-010, FR-011, FR-013, NFR-002 | Promoted to Verified after `ReviewServiceUnitTest`, PostgreSQL 16 `ReviewControllerIT` (`TC-040`–`TC-045`), Vitest (`MovieReviewsSection.test.tsx`), Playwright E2E (`TC-046`), and `VERIFY-2026-12-07-phase8-watchlist-reviews.md` | AI verifier (evidence-backed) |
| 2026-12-07 | NFR-001, NFR-003, NFR-005 | Promoted to Verified after implementing runtime `/api/v1/[...path]` proxy (`route.ts`) and passing live `TC-004` Next.js + Spring Boot + PostgreSQL 16 E2E (`proxy-live.spec.ts`) alongside WireMock resilience and full suite verification (`VERIFY-2026-12-07-final-hardening.md`); `NFR-004` stays `Approved` pending manual checklist sign-off | AI verifier (evidence-backed) |
| 2026-12-07 | NFR-004 (SPEC-001), OQ-FRD-009 | TMDB attribution notice changed to the API Terms §3 wording (owner decision D-1); footer and tests updated (`CHORE-012`). NFR-004 remains `Approved` | Human project owner |
| 2026-12-07 | NFR-004 (UI shell) | Site renamed from CineVault to **VH Movie** in all UI text and page titles through the shared `APP_NAME` constant (`CHORE-017`); no behaviour change. NFR-004 remains `Approved` | Human project owner |
| 2026-12-08 | FR-016–FR-029, NFR-006, OQ-FRD-013–OQ-FRD-021 | Drafted admin portal requirements (Increment D), public help page, and change requests on FR-005, FR-013, FR-014, NFR-002 and Data Requirements (`CHORE-018`, PD-015–PD-026) | Pending |
| 2026-12-08 | FR-016–FR-029, NFR-006 | Approved by owner; OQ-FRD-016–OQ-FRD-021 resolved with the proposed defaults; FR-026 acceptance extended for OQ-FRD-017 | Human project owner |
| 2026-12-08 | FR-005, FR-011, FR-013, FR-014, NFR-002 | Amended per approved change requests OQ-FRD-013, OQ-FRD-014, OQ-FRD-017; status returned to `Approved` pending re-verification under SPEC-006 | Human project owner |
| 2026-12-08 | §3 Data Requirements | Increment D additions approved (OQ-FRD-015; Flyway `V5`) | Human project owner |
| 2026-12-08 | FR-005, FR-011, FR-013, FR-014, FR-016–FR-029, NFR-002 | Promoted to Verified: every linked TC passes (backend TC-066–TC-091, frontend TC-092–TC-102; `VERIFY-2026-12-08-increment-d.md`). Status lines only; requirement text unchanged. NFR-006 stays `Approved` pending owner TC-103 | AI verifier (evidence-backed) |
| 2026-12-08 | NFR-004, NFR-006 | Promoted to Verified after owner manual sign-off: NFR-004 checklist (incl. the updated 768px navbar and footer) and TC-103 admin checklist pass (`VERIFY-2026-12-07-nfr004-manual-acceptance.md` §13, `VERIFY-2026-12-08-increment-d.md`) | Human project owner |
| 2026-12-08 | FR-005, FR-011, FR-013, FR-014, NFR-002 | Stale inline "re-verification pending" notes replaced with "re-verified under SPEC-006 on 2026-12-08" (owner request; amendment history kept) |
| 2026-12-08 | FR-030–FR-043, NFR-007, OQ-FRD-022–OQ-FRD-032 | Drafted admin movie catalogue requirements, §3 Increment E data block, change requests on FR-007–FR-011, FR-013, FR-018, FR-022, FR-025–FR-028, NFR-006 and §3, and open questions with proposed defaults (`CHORE-021`, PD-027–PD-043) | Pending |
| 2026-12-08 | FR-030–FR-043, NFR-007, OQ-FRD-022–OQ-FRD-032 | Approved by owner. Change requests applied to FR-007–FR-011, FR-013, FR-018, FR-022, FR-025–FR-028, NFR-006 and §3; these return to `Approved` until re-verified under SPEC-007. OQ-FRD-028–OQ-FRD-032 defaults approved | Human project owner | Human project owner |

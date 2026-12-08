# SPEC-006: Admin Portal, Review Moderation, Audit Log and Help Page (Increment D)

> **Implements:** FR-016, FR-017, FR-018, FR-019, FR-020, FR-021, FR-022, FR-023, FR-024, FR-025, FR-026, FR-027, FR-028, FR-029, NFR-006
> **Amends (approved change requests):** FR-005, FR-014, NFR-002 (OQ-FRD-013); FR-013 (OQ-FRD-014); FR-011 (OQ-FRD-017); Data Requirements (OQ-FRD-015). Changes the behaviour described in SPEC-003 §2 (request authentication) and SPEC-005 §2.1 (public review reads, owner edit) as stated below; those SPECs are otherwise unchanged.
> **Decisions:** PD-015–PD-026
> **Author / role:** Claude / architect (`CHORE-018`)
> **Status:** Approved (owner, 2026-12-08, including A-1–A-5; A-6 approved 2026-12-08 during verification)
> **Last Updated:** 2026-12-08

---

## 1. Summary

Adds an admin area at `/admin` inside the existing Next.js app, backed by `/api/v1/admin/**` endpoints that only active administrators can call. Administrators see summary counts, suspend or reactivate non-admin users, hide or restore reviews, and read an append-only audit log. Every authenticated request now uses the user's stored status and role, so suspension takes effect on the next request. Hidden reviews leave public lists and averages but stay visible to their author with a "Hidden by moderator" notice. A static public `/help` page is added. One Flyway migration (`V5`) adds review visibility and the audit table.

---

## 2. Design

### 2.1 Request authentication (FR-021; amends SPEC-003)

`JwtAuthenticationFilter` keeps validating the `access_token` cookie, then loads the user's current state with one primary-key query:

```java
// UserRepository
@Query("SELECT u.role AS role, u.status AS status FROM UserEntity u WHERE u.id = :id")
Optional<UserAuthState> findAuthStateById(@Param("id") UUID id);
```

| Stored state | Result |
|---|---|
| Row exists, `status = ACTIVE` | Authenticated as `AuthenticatedUser(userId, storedRole)` with authority `ROLE_<storedRole>`. The token's `role` claim is ignored for authorization. |
| Row exists, `status = SUSPENDED` | Security context left empty: the request is anonymous. |
| No row | Security context left empty. |

- Protected endpoints therefore return `401` through the existing entry point. Public endpoints (`GET /movies/**`, `GET /movies/{id}/reviews`, `/auth/*`) behave exactly as for an anonymous visitor (`isOwner: false`).
- No caching of the lookup: a cache would reintroduce a delay that PD-019 rules out. Cost: one indexed PK lookup per request that carries an access cookie.
- Refresh (`AuthService.refresh`) and login already refuse non-`ACTIVE` users with a generic `401`; this SPEC adds tests for them (FR-005/FR-014 amendments). Refresh `401` already clears cookies in `AuthController`.

### 2.2 Admin authorization (FR-016)

- `SecurityConfig`: add `.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")` before `.anyRequest().authenticated()`.
- Defence in depth: enable `@EnableMethodSecurity` and annotate each admin controller class `@PreAuthorize("hasRole('ADMIN')")`.
- CSRF: unchanged. Admin writes are not in the `ignoringRequestMatchers` list, so a missing or wrong `X-CSRF-TOKEN` gets `403 FORBIDDEN` from the existing `accessDeniedHandler`.
- Because roles come from the database (2.1), a demoted or suspended admin loses access on the next request.

### 2.3 Backend modules

New package `com.moviewebsite.api.admin`:

| Class | Responsibility |
|---|---|
| `controller/AdminDashboardController` | `GET /admin/dashboard/summary` |
| `controller/AdminUserController` | `GET /admin/users`, `PATCH /admin/users/{userId}/status` |
| `controller/AdminReviewController` | `GET /admin/reviews`, `PATCH /admin/reviews/{reviewId}/visibility` |
| `controller/AdminAuditController` | `GET /admin/audit-log` |
| `service/AdminDashboardService` | Counts (FR-018) |
| `service/AdminUserService` | Search and status change (FR-019, FR-020) |
| `service/ReviewModerationService` | Moderation list, hide, restore (FR-022–FR-024) |
| `bootstrap/AdminBootstrapRunner` | `ApplicationRunner` for FR-017 |
| `dto/*` | `AdminSummaryDto`, `AdminUserDto`, `UpdateUserStatusRequest`, `AdminReviewDto`, `UpdateReviewVisibilityRequest`, `AuditEntryDto` |
| `error/AdminConflictException` | One exception carrying an error `code`, mapped to `409` |

New package `com.moviewebsite.api.audit`:

| Class | Responsibility |
|---|---|
| `domain/AdminAuditEntryEntity` | Immutable entity (`@org.hibernate.annotations.Immutable`, all columns `updatable = false`, no setters) |
| `domain/AuditAction`, `domain/AuditTargetType` | Enums |
| `repository/AdminAuditRepository` | Extends `org.springframework.data.repository.Repository` (**not** `JpaRepository`) and declares only `save`, `findAll(Specification, Pageable)` and count methods, so no delete or bulk update exists in the code base |
| `service/AuditLogService` | `record(...)` with `@Transactional(propagation = MANDATORY)`: it throws if called outside the caller's transaction, which guarantees the entry and the change commit or roll back together (FR-027) |

Changes to existing code:

| File | Change |
|---|---|
| `UserEntity` | Add `setStatus`, `setRole`, `setUpdatedAt` (package-level use by admin services and bootstrap) |
| `UserRepository` | `findAuthStateById`, `findByIdForUpdate` (`@Lock(PESSIMISTIC_WRITE)`), counts, search via `JpaSpecificationExecutor<UserEntity>` |
| `RefreshTokenRepository` | `revokeAllActiveForUser(userId, revokedAt)` (`@Modifying` bulk update) |
| `ReviewEntity` | Add `visibility` (`ReviewVisibility` enum), `hiddenAt`, `hiddenBy` (`@ManyToOne(fetch = LAZY)` to `UserEntity`, nullable) |
| `ReviewRepository` | Visible-only aggregate; viewer-aware list; `findByIdForUpdate`; counts; `JpaSpecificationExecutor<ReviewEntity>` |
| `ReviewDto` | Add `hiddenByModerator` (boolean) |
| `ReviewService` | Use the new queries (2.5); refuse owner edits of hidden reviews (2.6) |
| `GlobalExceptionHandler` | Map `AdminConflictException` → `409` with its code; `ReviewHiddenException` → `409 REVIEW_HIDDEN`; `HttpRequestMethodNotSupportedException` → `405 METHOD_NOT_ALLOWED` (today it falls through to `500`) |
| `AuthService` | Extract the existing `normalizeEmail` into `common/util/EmailNormalizer` so registration, login and bootstrap share one rule |
| `application.yml` | `app.admin.bootstrap-email: ${ADMIN_BOOTSTRAP_EMAIL:}` |

### 2.4 Status change (FR-020)

`AdminUserService.changeStatus(actorId, userId, request)` in one `@Transactional` method:

1. Request validation (`400`): `status` in `ACTIVE | SUSPENDED`; `reason` trimmed in the record's compact constructor (as `CreateReviewRequest` does), then `@NotBlank @Size(max = 500)`.
2. `findByIdForUpdate(userId)` (row lock, so two concurrent suspends cannot both write an audit entry) → `404 USER_NOT_FOUND`.
3. `userId == actorId` → `409 SELF_STATUS_CHANGE`.
4. Target role `ADMIN` → `409 ADMIN_TARGET_NOT_ALLOWED`.
5. Target status already equals requested → `409 STATUS_UNCHANGED`.
6. Set status and `updatedAt = now`. If `SUSPENDED`: `revokeAllActiveForUser(userId, now)`.
7. `auditLogService.record(actorId, USER_SUSPENDED | USER_REACTIVATED, USER, userId, reason, before, after)`.
8. Return `AdminUserDto`.

Checks 3–5 run in this order, so a self-change is reported as `SELF_STATUS_CHANGE` even if it is also a no-op. Rejected requests write nothing (OQ-FRD-018).

### 2.5 Public review reads (FR-025, FR-026; amends SPEC-005)

```sql
-- summary: always visible-only, for every viewer (including the author)
SELECT COUNT(r), AVG(r.rating) FROM reviews r
 WHERE r.tmdb_movie_id = :id AND r.visibility = 'VISIBLE'

-- list: visible reviews, plus the viewer's own hidden review
SELECT r FROM reviews r JOIN FETCH r.user
 WHERE r.tmdb_movie_id = :id
   AND (r.visibility = 'VISIBLE' OR (:viewerId IS NOT NULL AND r.user.id = :viewerId))
 ORDER BY r.updated_at DESC
```

- `ReviewDto.hiddenByModerator = (visibility == HIDDEN)`. Only the author can ever receive a `true` value.
- The moderation reason is never put in `ReviewDto` (OQ-FRD-019).
- For the author, `reviews.totalItems` may be one higher than `reviewCount`: the page includes their hidden review, the summary does not. The UI uses `reviewCount` for the headline count.

### 2.6 Owner edit and delete of hidden reviews (FR-011 amendment, OQ-FRD-017)

- `PATCH /reviews/{id}`: after the existing `404` and ownership (`403`) checks, a hidden review → `409 REVIEW_HIDDEN`, no change.
- `DELETE /reviews/{id}`: unchanged; deleting a hidden review is allowed. The audit log is not touched (it records admin actions only).
- `POST /movies/{id}/reviews` while a hidden review exists: unchanged `409 REVIEW_ALREADY_EXISTS` (FR-010, FR-026). After a delete, a new review is created `VISIBLE`.

### 2.7 Moderation (FR-022–FR-024)

`ReviewModerationService.changeVisibility(actorId, reviewId, request)` in one `@Transactional` method: validate (`400`), lock row (`404 REVIEW_NOT_FOUND`), compare (`409 VISIBILITY_UNCHANGED`), then:

| Target | Row changes | Audit action |
|---|---|---|
| `HIDDEN` | `visibility = HIDDEN`, `hidden_at = now`, `hidden_by_user_id = actorId` | `REVIEW_HIDDEN` |
| `VISIBLE` | `visibility = VISIBLE`, `hidden_at = NULL`, `hidden_by_user_id = NULL` | `REVIEW_RESTORED` |

`rating`, `content` and `updated_at` are never changed by moderation, so public ordering and the author's "Edited" marker stay correct. Administrators may moderate any review, including their own; that is not a self-targeted action under OQ-FRD-018, which concerns account status.

### 2.8 Bootstrap (FR-017)

`AdminBootstrapRunner.run()`:

1. Read `app.admin.bootstrap-email`. Blank → return silently.
2. Normalize with `EmailNormalizer`.
3. In one transaction (via a `@Transactional` service method, not on the runner itself):
   - `findByEmail` → absent: `log.warn("Admin bootstrap skipped: no matching account")`.
   - `SUSPENDED`: `log.warn("Admin bootstrap skipped: account is not active")`.
   - Already `ADMIN`: `log.info("Admin bootstrap: account already ADMIN")`, nothing written.
   - Else: conditional update `UPDATE users SET role='ADMIN', updated_at=now WHERE id=:id AND role='USER'`. If 1 row changed, `auditLogService.record(null, ADMIN_BOOTSTRAPPED, USER, id, null, "USER", "ADMIN")`. The conditional update keeps two instances starting at once from writing two entries.
4. Any exception is caught at the runner level and logged as `log.warn("Admin bootstrap failed: {}", ex.getClass().getSimpleName())`. Startup continues.

Log lines never contain the email address or user ID. `SensitiveLoggingTest`-style capture verifies this.

### 2.9 Dashboard counts (FR-018)

`AdminDashboardService.summary()` runs `@Transactional(readOnly = true, isolation = REPEATABLE_READ)` so all counts come from one PostgreSQL snapshot:

| Field | Query |
|---|---|
| `totalUsers`, `activeUsers`, `suspendedUsers`, `adminUsers` | `count()`, `countByStatus`, `countByRole` |
| `totalReviews`, `visibleReviews`, `hiddenReviews` | `count()`, `countByVisibility` |
| `watchlistItems`, `usersWithWatchlistItems` | `count()`, `SELECT COUNT(DISTINCT w.user.id)` |
| `generatedAt` | `Instant.now()` |

No TMDB call is made.

### 2.10 Search and filtering (FR-019, FR-022, FR-028)

- **Paging:** all admin lists use 1-based paging like the rest of the API: `page` `1–500` (default `1`), `size` `1–50` (default `20`), returning the existing `PagedResponse<T>`. Out-of-range values → `400 VALIDATION_ERROR`.
- **Filters:** built with JPA `Specification`s; each optional filter adds one predicate.
- **User search `q`:** trimmed; blank is treated as absent; over 100 characters → `400`. `%`, `_` and `\` are escaped, then matched as `LOWER(email) LIKE :p ESCAPE '\'` OR `LOWER(display_name) LIKE :p`, with `p = '%' + lower(escaped) + '%'`.
- **Audit log:** `targetId` without `targetType` → `400 VALIDATION_ERROR`.
- **Unknown values:** unknown enum values and malformed UUIDs reach the existing `MethodArgumentTypeMismatchException` handler → `400`.
- **Sort orders (fixed, not client-selectable):**
  - users: `created_at DESC, id`
  - reviews: `updated_at DESC, id`
  - audit: `created_at DESC, id`

### 2.11 Frontend

Routes (route group `(admin)`; nested inside the existing root layout, so the site `Navbar` and `Footer` with TMDB attribution stay; no existing page moves):

```text
src/app/(admin)/admin/layout.tsx        → <AdminGuard><AdminShell>{children}</AdminShell></AdminGuard>
src/app/(admin)/admin/page.tsx          → AdminDashboardClient
src/app/(admin)/admin/users/page.tsx    → AdminUsersClient
src/app/(admin)/admin/reviews/page.tsx  → AdminReviewsClient
src/app/(admin)/admin/audit-log/page.tsx→ AdminAuditLogClient
src/app/help/page.tsx                   → static server component (FR-029)
```

Components (`src/components/admin/`):

| Component | Behaviour |
|---|---|
| `AdminGuard` | Uses `useAuth()`. Shows a skeleton while loading. Anonymous → "Sign in required" with a link to `/login?next=/admin` (through `safe-redirect`). Role not `ADMIN` → "Access denied" heading, no admin API calls made. Otherwise renders children. A UX convenience only; the backend enforces access. |
| `AdminShell` | `<nav aria-label="Admin">` with Overview, Users, Reviews, Audit log. `aria-current="page"` on the active link. A horizontal, wrapping link row below `lg`; a left sidebar at `lg` and up. |
| `AdminDataState` | Shared loading skeleton / empty message / error with **Retry** button, used by all four views (DRY). |
| `ReasonConfirmDialog` | `role="dialog"` `aria-modal="true"`, labelled by its title. Contains: a summary of the action, a required reason `<textarea>` (`maxLength=500`, live counter, `FieldError` linked by `aria-describedby`), and Cancel/Confirm. Focus moves to the textarea on open. Tab is trapped using the focus-guard approach from LESSONS_LEARNED (BUG-002). Escape or Cancel closes and returns focus to the trigger. Confirm is disabled until the trimmed reason is 1–500 characters. Server errors (`409` message) are shown inside the dialog. |
| `AdminDashboardClient` | Count tiles in a responsive grid (1 / 2 / 4 columns) with `generatedAt`. |
| `AdminUsersClient` | Search form (text input + status and role selects + Search button; Enter submits). Results in a table inside an `overflow-x-auto` region with a visually hidden caption. Each non-admin row other than the viewer's own has "Suspend" or "Reactivate", which opens `ReasonConfirmDialog`. Admin rows and the viewer's own row show no action. After success the row updates in place. Uses `PaginationControls`. |
| `AdminReviewsClient` | Visibility select (All / Visible / Hidden) and optional movie ID filter. Each row shows the movie ID as a link to `/movies/{tmdbMovieId}`, plus author display name, rating, content (plain text, clamped with a "Show more" toggle), dates, and a visibility badge. "Hide" or "Restore" opens the dialog. |
| `AdminAuditLogClient` | Action and target type selects, target ID and actor ID inputs. Read-only table: time, action, actor ID (or "System"), target type and ID, before → after, reason. No write controls. |

Other frontend changes:

| File | Change |
|---|---|
| `src/lib/admin-api.ts` | Typed calls through the existing `api-client` (adds `X-CSRF-TOKEN` on writes) |
| `src/types/admin.ts` | DTO types |
| `Navbar.tsx` | "Admin" link only when `user.role === "ADMIN"`, in both desktop and mobile menus. Must not overflow at 768px when signed in (LESSONS_LEARNED F-1). Below `lg` (768–1023px) the Admin link is icon-only and, for admins only, the account link collapses to its icon; both keep their text as the accessible name and tooltip (A-6). |
| `Footer.tsx` | "Help" link to `/help` |
| `MovieReviewsSection.tsx` | Own review with `hiddenByModerator` shows a "Hidden by moderator" badge and help text "Only you can see this review." It hides Edit and keeps Delete. The headline count uses `reviewCount`. |
| `src/types/review.ts` | `hiddenByModerator` |

Mid-session `401`/`403` from an admin API call (for example, the admin was suspended elsewhere): the view calls `refreshUser()`, so `AdminGuard` re-evaluates and shows the sign-in or access-denied screen.

**`/help` content (FR-029):**
- Five `<section>`s with `<h2>` headings:
  1. Accounts and sign-in
  2. Your watchlist
  3. Reviews, including what "Hidden by moderator" means
  4. Where movie data comes from: reuses `TMDB_ATTRIBUTION_NOTICE` from `src/lib/attribution.ts` and links to TMDB
  5. "VH Movie does not stream or host movies"
- No form elements.
- Page title `Help — ${APP_NAME}`.

---

## 3. Interfaces

Base path `/api/v1`. All admin endpoints require the `access_token` cookie of an active `ADMIN`; `PATCH` endpoints also need `X-CSRF-TOKEN`. Every admin endpoint can also return `401`/`403` as in FR-016. Full schemas: [openapi.yaml](../architecture/openapi.yaml) (tag `Admin`).

| Method & path | Request | Success | Errors |
|---|---|---|---|
| `GET /admin/dashboard/summary` | — | `200 AdminSummaryDto` | — |
| `GET /admin/users` | `q`, `status`, `role`, `page`, `size` | `200 PagedResponse<AdminUserDto>` | `400` |
| `PATCH /admin/users/{userId}/status` | `{ "status": "SUSPENDED", "reason": "Spam reviews" }` | `200 AdminUserDto` | `400`, `404 USER_NOT_FOUND`, `409 SELF_STATUS_CHANGE` / `ADMIN_TARGET_NOT_ALLOWED` / `STATUS_UNCHANGED` |
| `GET /admin/reviews` | `visibility` (`ALL` default), `tmdbMovieId`, `authorId`, `page`, `size` | `200 PagedResponse<AdminReviewDto>` | `400` |
| `PATCH /admin/reviews/{reviewId}/visibility` | `{ "visibility": "HIDDEN", "reason": "Abusive language" }` | `200 AdminReviewDto` | `400`, `404 REVIEW_NOT_FOUND`, `409 VISIBILITY_UNCHANGED` |
| `GET /admin/audit-log` | `action`, `targetType`, `targetId`, `actorId`, `page`, `size` | `200 PagedResponse<AuditEntryDto>` | `400` |
| any other method on `/admin/audit-log` | — | — | `405 METHOD_NOT_ALLOWED` |

Changed existing endpoints:

| Endpoint | Change |
|---|---|
| `GET /movies/{id}/reviews` | Hidden reviews excluded except the viewer's own; `ReviewDto.hiddenByModerator` added |
| `PATCH /reviews/{id}` | New `409 REVIEW_HIDDEN` |

Examples:

```json
// AdminSummaryDto
{ "totalUsers": 4, "activeUsers": 3, "suspendedUsers": 1, "adminUsers": 1,
  "totalReviews": 4, "visibleReviews": 3, "hiddenReviews": 1,
  "watchlistItems": 5, "usersWithWatchlistItems": 2,
  "generatedAt": "2026-12-08T10:00:00Z" }

// AdminUserDto (no passwordHash, no tokens)
{ "id": "0b7c…", "email": "ann@example.com", "displayName": "Ann",
  "role": "USER", "status": "SUSPENDED", "createdAt": "2026-12-01T09:00:00Z" }

// AdminReviewDto (no email, no TMDB title)
{ "id": "5f1e…", "tmdbMovieId": 550, "authorId": "0b7c…", "authorDisplayName": "Ann",
  "rating": 1, "content": "…", "visibility": "HIDDEN",
  "hiddenAt": "2026-12-08T10:05:00Z",
  "createdAt": "2026-12-02T12:00:00Z", "updatedAt": "2026-12-02T12:00:00Z" }

// AuditEntryDto (IDs only)
{ "id": "9a2d…", "actorId": "e41c…", "action": "REVIEW_HIDDEN", "targetType": "REVIEW",
  "targetId": "5f1e…", "reason": "Abusive language",
  "beforeState": "VISIBLE", "afterState": "HIDDEN", "createdAt": "2026-12-08T10:05:00Z" }
```

---

## 4. Data Changes

Flyway `V5__admin_moderation_and_audit.sql` (PD-022). Additive only; existing rows get `visibility = 'VISIBLE'`. Full definitions in [DATABASE-ERD.md](../architecture/DATABASE-ERD.md) §3.

```sql
ALTER TABLE reviews
    ADD COLUMN visibility        VARCHAR(20) NOT NULL DEFAULT 'VISIBLE',
    ADD COLUMN hidden_at         TIMESTAMPTZ NULL,
    ADD COLUMN hidden_by_user_id UUID        NULL REFERENCES users (id) ON DELETE SET NULL,
    ADD CONSTRAINT chk_reviews_visibility CHECK (visibility IN ('VISIBLE', 'HIDDEN')),
    ADD CONSTRAINT chk_reviews_hidden_at CHECK ((visibility = 'HIDDEN') = (hidden_at IS NOT NULL));

CREATE INDEX idx_reviews_visibility_updated ON reviews (visibility, updated_at DESC);

CREATE TABLE admin_audit_log (
    id           UUID         PRIMARY KEY,
    actor_id     UUID         NULL,
    action       VARCHAR(40)  NOT NULL,
    target_type  VARCHAR(20)  NOT NULL,
    target_id    UUID         NOT NULL,
    reason       VARCHAR(500) NULL,
    before_state VARCHAR(20)  NULL,
    after_state  VARCHAR(20)  NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_audit_action CHECK (action IN
        ('ADMIN_BOOTSTRAPPED', 'USER_SUSPENDED', 'USER_REACTIVATED', 'REVIEW_HIDDEN', 'REVIEW_RESTORED')),
    CONSTRAINT chk_audit_target_type CHECK (target_type IN ('USER', 'REVIEW')),
    CONSTRAINT chk_audit_actor CHECK (actor_id IS NOT NULL OR action = 'ADMIN_BOOTSTRAPPED'),
    CONSTRAINT chk_audit_reason CHECK (reason IS NOT NULL OR action = 'ADMIN_BOOTSTRAPPED')
);

CREATE INDEX idx_audit_created        ON admin_audit_log (created_at DESC);
CREATE INDEX idx_audit_action_created ON admin_audit_log (action, created_at DESC);
CREATE INDEX idx_audit_target         ON admin_audit_log (target_type, target_id, created_at DESC);
CREATE INDEX idx_audit_actor          ON admin_audit_log (actor_id, created_at DESC);
```

- **No foreign keys on `admin_audit_log`.** `actor_id` and `target_id` are plain IDs, so entries survive if a user or review row is later deleted (for example, an author deleting a hidden review). This meets "kept indefinitely" (PD-021) and "IDs only, no PII".
- **`hidden_by_user_id` uses `ON DELETE SET NULL`**, so deleting an admin account never deletes reviews.
- **Append-only is enforced in the application** (2.3: immutable entity, repository with no update or delete). A database trigger was considered and not chosen: it adds operational complexity, and no approved requirement asks for protection against direct database access.
- **The future TMDB retention migration takes the next free version** (expected `V6`; `docs/compliance/` updated).

---

## 5. Edge Cases & Error Handling

| Case | Expected behaviour |
|------|--------------------|
| Admin suspended or demoted (direct DB change) while signed in | Next request is anonymous (`401`) or non-admin (`403`); the admin UI switches to the sign-in or access-denied screen |
| Two admins suspend the same user at the same time | Row lock serializes them: the first succeeds with one audit entry; the second gets `409 STATUS_UNCHANGED` |
| Two app instances start with the same `ADMIN_BOOTSTRAP_EMAIL` | Conditional update: exactly one promotion and one audit entry |
| `ADMIN_BOOTSTRAP_EMAIL` with spaces or upper case | Normalized like registration; matches the account |
| Bootstrap with database unavailable | Warning logged (class name only); startup continues; Flyway or Hikari failures behave as today |
| Suspended user calls `POST /auth/logout` | `204`; cookies cleared (endpoint is public and idempotent) |
| Suspended user's existing refresh token after reactivation | Still revoked; the user must sign in again |
| Author views a movie where their only review is hidden | List shows their review with the notice; `reviewCount: 0`, `averageRating: null` |
| Author edits a hidden review | `409 REVIEW_HIDDEN`; non-owner gets `403` first |
| Author deletes a hidden review, then posts again | `204`, then `201` with `visibility VISIBLE`; earlier audit entries are kept |
| Hide or restore with `reason` of only spaces | `400 VALIDATION_ERROR` (trimmed to empty) |
| `q` containing `%` or `_` | Matched literally |
| `GET /admin/audit-log?targetId=…` without `targetType` | `400 VALIDATION_ERROR` |
| `PUT`/`PATCH`/`DELETE /admin/audit-log` | `405 METHOD_NOT_ALLOWED`; `/admin/audit-log/{id}` (any method) → `404` |
| Audit insert fails | Transaction rolls back; `500 INTERNAL_ERROR` without details; status and tokens unchanged |
| Review text containing HTML | Rendered as plain text (React escaping) in admin and public views |
| Very long review in the admin table | Clamped to 3 lines with a keyboard-operable "Show more" toggle |

---

## 6. Acceptance Criteria → Test Cases

Backend tests live under `backend/src/test/java/com/moviewebsite/api/` (`admin/`, `audit/`, `auth/`, `review/`, `common/`); frontend tests under `frontend/tests/`.

| Criterion (Given / When / Then) | TC ID | Type |
|---|---|---|
| FR-016: anonymous → `401` on every admin endpoint | TC-066 | integration |
| FR-016, NFR-002: active `USER` → `403` on every admin endpoint, no admin data | TC-067 | integration |
| FR-016: active `ADMIN` → `200` on admin reads | TC-068 | integration |
| FR-016, NFR-001: admin write without CSRF → `403`, nothing changes | TC-069 | integration |
| FR-017: active `USER` promoted once; restart adds nothing | TC-070 | integration |
| FR-017: unset / no match / suspended → no change, startup OK, email never logged | TC-071 | unit |
| FR-018: seeded counts exact; empty DB counts | TC-072 | integration |
| FR-019: `q` case-insensitive and literal; filters; newest first | TC-073 | integration |
| FR-019: no secret fields; `400` on invalid params | TC-074 | integration |
| FR-020, FR-027: suspend revokes tokens and writes one audit entry | TC-075 | integration |
| FR-020, FR-027: reactivate writes entry; user can sign in | TC-076 | integration |
| FR-020: self / admin target / unchanged → `409`; bad reason → `400`; unknown → `404`; nothing written | TC-077 | integration |
| FR-021, FR-005, FR-014: suspended user with live token → `401` on `/users/me`, generic `401` on login and refresh with cookies cleared, public endpoints work | TC-078 | integration |
| FR-021, FR-016, NFR-002: stored role wins over token claim | TC-079 | integration |
| FR-021: filter uses stored state (active / suspended / deleted) | TC-080 | unit |
| FR-022: filters, order, no email, `400` on invalid params | TC-081 | integration |
| FR-023, FR-027: hide keeps content; one entry; repeat → `409` | TC-082 | integration |
| FR-024, FR-027: restore returns review to public list; repeat → `409` | TC-083 | integration |
| FR-025, FR-013: hidden excluded from list and summary | TC-084 | integration |
| FR-026, FR-010: author sees own hidden review; second review → `409` | TC-085 | integration |
| FR-011 (OQ-FRD-017): edit hidden → `409`; delete then repost → `201` | TC-086 | integration |
| FR-027: audit failure rolls back the change | TC-087 | integration |
| FR-027: entry fields correct; no PII; no update or delete API | TC-088 | integration + unit |
| FR-028: filters, newest first, `400` on bad filters | TC-089 | integration |
| FR-028: write methods refused (`405`/`404`, not `500`) | TC-090 | integration |
| FR-023, FR-027, NFR-005: `V5` applies on populated `V4` data | TC-091 | integration |
| FR-016, NFR-006: guard states | TC-092 | unit |
| FR-018, NFR-006: dashboard states | TC-093 | unit |
| FR-019, FR-020, NFR-006: users view | TC-094 | unit |
| NFR-006: reason dialog accessibility | TC-095 | unit |
| FR-022–FR-024, NFR-006: reviews view | TC-096 | unit |
| FR-028, NFR-006: audit view | TC-097 | unit |
| FR-026, FR-011: hidden notice in movie reviews | TC-098 | unit |
| FR-029: help page and footer link | TC-099 | unit |
| FR-018–FR-028: admin journey by keyboard | TC-100 | e2e |
| NFR-006, FR-029: viewports and focus | TC-101 | e2e |
| FR-016, NFR-006: non-admins blocked in UI; Admin link only for admins | TC-102 | e2e |
| NFR-006: owner keyboard/accessibility checklist | TC-103 | manual |

Full steps and expected results: `docs/tests/TEST-PLAN.md`.

---

## 7. Security / Performance Notes

- **Authorization is enforced in three places:** URL rule, method security, and the stored role from 2.1. The UI guard is cosmetic.
- **Data minimization:**
  - No password hash, token, or token hash appears in any admin DTO (`AdminUserDto` is an explicit record, never the entity).
  - Audit entries hold IDs only.
  - Admin review views hold no email.
- **Logging:** bootstrap and admin services never log emails, reasons, or review text. Reasons are user-supplied and may contain personal data, so they stay in the database only.
- **Abuse:** admin endpoints are not rate-limited, because only authenticated admins reach them. Login rate limiting (FR-005) still protects admin accounts.
- **Per-request lookup (2.1):**
  - One PK lookup on `users` per authenticated request; expected under 2 ms on the local Testcontainers database. The verify report will record a before/after timing of `GET /users/me`.
  - If this later matters, a short cache is a separate requirement change, because PD-019 requires immediacy.
- **Indexes:** `idx_reviews_visibility_updated` serves the moderation list; the existing `idx_reviews_movie_updated` still serves public reads (filter on `visibility` applied per movie).
- **TMDB:** nothing new is fetched or stored. Admin views link to `/movies/{id}` instead of showing titles (PD-023, OQ-FRD-011).
- **Secrets:** `ADMIN_BOOTSTRAP_EMAIL` is not secret but is environment-specific. `.env.example` gets an empty placeholder.

---

## 8. Files Expected to Change

Backend:
- `backend/src/main/resources/db/migration/V5__admin_moderation_and_audit.sql` (new)
- `backend/src/main/resources/application.yml`, `backend/src/main/resources/application-test.yml`
- `backend/src/main/java/com/moviewebsite/api/admin/**` (new)
- `backend/src/main/java/com/moviewebsite/api/audit/**` (new)
- `backend/src/main/java/com/moviewebsite/api/common/util/EmailNormalizer.java` (new)
- `backend/src/main/java/com/moviewebsite/api/config/SecurityConfig.java`
- `backend/src/main/java/com/moviewebsite/api/auth/security/JwtAuthenticationFilter.java`
- `backend/src/main/java/com/moviewebsite/api/auth/service/AuthService.java`
- `backend/src/main/java/com/moviewebsite/api/auth/repository/RefreshTokenRepository.java`
- `backend/src/main/java/com/moviewebsite/api/user/domain/UserEntity.java`
- `backend/src/main/java/com/moviewebsite/api/user/repository/UserRepository.java`
- `backend/src/main/java/com/moviewebsite/api/user/domain/UserAuthState.java` (new projection)
- `backend/src/main/java/com/moviewebsite/api/review/**` (entity, `ReviewVisibility`, repository, DTO, service, `ReviewHiddenException`)
- `backend/src/main/java/com/moviewebsite/api/watchlist/repository/WatchlistRepository.java` (distinct-user count)
- `backend/src/main/java/com/moviewebsite/api/common/error/GlobalExceptionHandler.java`
- `backend/src/test/java/com/moviewebsite/api/admin/**`, `audit/**` (new)
- `backend/src/test/java/com/moviewebsite/api/auth/AuthAndSessionIT.java`, `auth/JwtAuthenticationFilterTest.java` (new)
- `backend/src/test/java/com/moviewebsite/api/review/ReviewControllerIT.java`, `review/ReviewServiceUnitTest.java`
- `backend/src/test/java/com/moviewebsite/api/common/FlywayMigrationIT.java`, `common/GlobalExceptionHandlerTest.java`

Frontend:
- `frontend/src/app/(admin)/admin/**` (new)
- `frontend/src/app/help/page.tsx` (new)
- `frontend/src/components/admin/**` (new)
- `frontend/src/components/layout/Navbar.tsx`, `frontend/src/components/layout/Footer.tsx`
- `frontend/src/components/reviews/MovieReviewsSection.tsx`
- `frontend/src/lib/admin-api.ts` (new), `frontend/src/types/admin.ts` (new), `frontend/src/types/review.ts`
- `frontend/tests/components/Admin*.test.tsx`, `ReasonConfirmDialog.test.tsx`, `HelpPage.test.tsx` (new); `MovieReviewsSection.test.tsx`, `Footer.test.tsx`
- `frontend/tests/e2e/admin.spec.ts`, `frontend/tests/e2e/admin-responsive-a11y.spec.ts` (new)

Config and docs:
- `.env.example`, `docker-compose.yml` (pass `ADMIN_BOOTSTRAP_EMAIL` through), `SETUP.md` (bootstrap instructions)
- `docs/architecture/openapi.yaml`, `docs/architecture/DATABASE-ERD.md`

---

## 9. Open Questions

None. All product questions were resolved in PD-015–PD-026 and OQ-FRD-013–OQ-FRD-021. Architect choices, approved by the owner on 2026-12-08:

- **A-1:** Admin pages keep the public site navbar and footer (nested layout) instead of a separate admin-only shell. This avoids moving every existing page into a new route group.
- **A-2:** Append-only enforced in the application, not by a database trigger (§4).
- **A-3:** Moderation does not change `updated_at`, so hiding and restoring do not reorder reviews or mark them "Edited".
- **A-4:** Admins may moderate their own reviews.
- **A-5:** No rate limit on admin endpoints.
- **A-6** (approved by the owner on 2026-12-08, after the TC-101 sweep): for admins at 768–1023px, the navbar Admin link and the account link show only their icons, so the signed-in header fits without the primary nav running under the right-hand cluster. Regular users' header is unchanged. Implemented in `CHORE-020`.

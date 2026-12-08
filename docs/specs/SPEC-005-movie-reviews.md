# SPEC-005: Public & Owned Movie Reviews

> **Implements:** FR-010, FR-011, FR-013, NFR-002, NFR-004, NFR-005
> **Author / role:** AI architect / architect
> **Status:** Approved
> **Last Updated:** 2026-12-07
> **Amended by:** SPEC-006 (2026-12-08) — public reads exclude hidden reviews and owners cannot edit hidden reviews (SPEC-006 §2.5–§2.6).

---

## 1. Summary

Implements publicly readable movie reviews and aggregate local ratings alongside authenticated 1–5 star review creation (one per user per movie), owner-only editing (`PATCH`), and owner-only deletion (`DELETE`), backed by PostgreSQL (`reviews`) and integrated into the `/movies/[id]` page.

---

## 2. Design

### 2.1 Backend (`review` module)
- **Entity (`Review`):** Maps to `reviews` (`id`, `user_id`, `tmdb_movie_id`, `rating`, `content`, `created_at`, `updated_at`).
- **Public Read (`GET /api/v1/movies/{tmdbMovieId}/reviews?page=1&size=10`):**
  - Accessible anonymously and when authenticated.
  - Validates `tmdbMovieId > 0`, `page >= 1`, `1 <= size <= 50`.
  - Computes `averageRating` (rounded to 1 decimal, `null` when `reviewCount == 0`) and `reviewCount` via aggregate query.
  - Maps each row to `ReviewDto`: `{ id, tmdbMovieId, authorDisplayName, rating, content, createdAt, updatedAt, isOwner }`.
  - `isOwner` is `true` only when an authenticated principal matches `review.userId` (allows the UI to show Edit/Delete buttons accurately without exposing `userId` or `email`).
  - Never includes `email`, `passwordHash`, or `role` in `ReviewDto`.
- **Create Review (`POST /api/v1/movies/{tmdbMovieId}/reviews`):**
  - Requires authenticated user + valid `X-CSRF-TOKEN`.
  - Validates `rating` (`@Min(1) @Max(5)`), optional `content` (`trim()`, converted to `null` if blank, `@Size(max = 2000)`).
  - Verifies movie exists via `MovieService` (`404` if nonexistent).
  - Enforces one review per `(user_id, tmdb_movie_id)`: pre-checks existence and handles `DataIntegrityViolationException` → `409 Conflict` (`REVIEW_ALREADY_EXISTS`).
  - Persists review and returns `201 Created` `ReviewDto` (`isOwner: true`).
- **Edit Review (`PATCH /api/v1/reviews/{reviewId}`):**
  - Requires authenticated user + valid `X-CSRF-TOKEN`.
  - Looks up review by `reviewId` (`404` if absent).
  - Verifies `review.getUser().getId().equals(principal.getUserId())`; otherwise throws `AccessDeniedException` → `403 Forbidden`.
  - Updates `rating` (if provided) and `content` (trimmed, `null` if blank, `<= 2000` chars) and `updated_at = now()`.
  - Returns `200 OK` `ReviewDto`.
- **Delete Review (`DELETE /api/v1/reviews/{reviewId}`):**
  - Requires authenticated user + valid `X-CSRF-TOKEN`.
  - Looks up review by `reviewId` (`404` if absent).
  - Verifies `review.getUser().getId().equals(principal.getUserId())`; otherwise `403 Forbidden`.
  - Deletes row and returns `204 No Content`.

### 2.2 Frontend (Movie Detail Page Reviews Section)
- Embedded inside `/movies/[id]` below movie metadata and cast:
  - **Summary Header:** Local average star rating + review count (e.g., `4.3 / 5 · 12 reviews`) or `"No reviews yet"`.
  - **Submit / Edit Form:**
    - Interactive 1–5 star rating picker (keyboard accessible radio/button group) + textarea (`maxLength=2000`, live character counter).
    - Shown to authenticated users who have not yet reviewed the movie; if the user already has a review, shows an `"Edit your review"` / `"Delete"` state on their review card.
    - Unauthenticated visitors see a `"Sign in to write a review"` link to `/login?next=/movies/{id}`.
  - **Review List:** Paginated review cards showing `authorDisplayName`, star rating, relative/formatted date (`Edited` indicator when `updatedAt > createdAt`), review text (plain text JSX, no raw HTML), and Edit/Delete actions when `isOwner == true` (with delete confirmation dialog).

---

## 3. Interfaces

- `GET /api/v1/movies/{tmdbMovieId}/reviews?page=1&size=10` → `200 OK` `MovieReviewsResponseDto` (`{ averageRating, reviewCount, reviews: PagedResponse<ReviewDto> }`)
- `POST /api/v1/movies/{tmdbMovieId}/reviews` (`{ rating, content? }`) → `201 Created` `ReviewDto`
- `PATCH /api/v1/reviews/{reviewId}` (`{ rating?, content? }`) → `200 OK` `ReviewDto`
- `DELETE /api/v1/reviews/{reviewId}` → `204 No Content`

*(Full schemas in [docs/architecture/openapi.yaml](file:///Users/themacstore/Downloads/movie-website-project/docs/architecture/openapi.yaml).)*

---

## 4. Data Changes

Flyway migration `V4__create_reviews_table.sql` (detailed in [docs/architecture/DATABASE-ERD.md](file:///Users/themacstore/Downloads/movie-website-project/docs/architecture/DATABASE-ERD.md)).

---

## 5. Edge Cases & Error Handling

| Case | Expected behaviour |
|------|--------------------|
| Anonymous user reads reviews | `200 OK`, `isOwner: false` on all items, no emails exposed |
| Anonymous user submits/edits/deletes review | `401 Unauthorized` |
| Rating `< 1` or `> 5` or null | `400 Bad Request` (`VALIDATION_ERROR`) |
| Review content `> 2000` characters | `400 Bad Request` (`VALIDATION_ERROR`) |
| Blank review content (`"   "`) | Normalized to `null` (rating-only review allowed) |
| Second review by same user on same movie | `409 Conflict` (`REVIEW_ALREADY_EXISTS`) |
| Non-owner `PATCH` or `DELETE` on `reviewId` | `403 Forbidden`, review unchanged |
| Invalid UUID `reviewId` or nonexistent `reviewId` | `400 Bad Request` / `404 Not Found` |

---

## 6. Acceptance Criteria → Test Cases

| Criterion (Given / When / Then) | TC ID | Type (unit / integration / e2e / manual) |
|---------------------------------|-------|------------------------------------------|
| Given movie with/without reviews, when `GET /movies/{id}/reviews` runs anonymously, then aggregate & reviews return without emails | TC-040 | integration |
| Given authenticated user with no prior review, when `POST /movies/{id}/reviews` runs with valid 1–5 rating, then `201` returns | TC-041 | integration |
| Given invalid rating/length, anonymous caller, or duplicate review, when `POST` runs, then `400`/`401`/`409` return | TC-042 | integration |
| Given review owner, when `PATCH /reviews/{reviewId}` runs with valid updates, then review updates and `updatedAt` advances | TC-043 | integration |
| Given review owner, when `DELETE /reviews/{reviewId}` runs, then `204` returns and row is removed | TC-044 | integration |
| Given non-owner, when `PATCH` or `DELETE /reviews/{reviewId}` runs, then `403` returns and DB is unchanged | TC-045 | integration |
| Given guest & signed-in browser users, when viewing, submitting, editing, and deleting reviews, then UI reflects changes | TC-046 | e2e |

---

## 7. Security / Performance Notes

- Aggregate rating query runs in SQL (`SELECT COUNT(r), AVG(r.rating) FROM reviews r WHERE r.tmdb_movie_id = :id`) rather than loading all review entities into memory.
- Future post-MVP admin moderation can reuse `reviews` table (e.g., adding `moderation_status` in a later Flyway `V5` migration) and `ROLE_ADMIN` checks without breaking `SPEC-005` contracts.

---

## 8. Files Expected to Change

- `backend/src/main/resources/db/migration/V4__create_reviews_table.sql`
- `backend/src/main/java/com/moviewebsite/api/review/**`
- `backend/src/test/java/com/moviewebsite/api/review/**`
- `frontend/src/components/reviews/**`
- `frontend/src/lib/reviews-api.ts`
- `frontend/src/types/review.ts`

---

## 9. Open Questions

None.

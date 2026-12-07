# SPEC-004: Personal Watchlist

> **Implements:** FR-007, FR-008, FR-009, NFR-002, NFR-004, NFR-005
> **Author / role:** AI architect / architect
> **Status:** Approved
> **Last Updated:** 2026-12-07

---

## 1. Summary

Implements authenticated personal watchlists backed by PostgreSQL (`watchlist_items`) with strict principal-derived ownership checks, minimal TMDB display snapshots (`movie_title`, `poster_path`, `release_year`) to prevent N+1 upstream calls when listing watchlists, detail-page save/remove toggling, and the `/watchlist` page.

---

## 2. Design

### 2.1 Backend (`watchlist` module)
- **Entity (`WatchlistItem`):** Maps to `watchlist_items` (`id`, `user_id`, `tmdb_movie_id`, `movie_title`, `poster_path`, `release_year`, `created_at`).
- **Adding a Movie (`POST /api/v1/users/me/watchlist`):**
  1. Extract `userId` strictly from authenticated `SecurityContext` principal (`@AuthenticationPrincipal`).
  2. Validate `tmdbMovieId > 0`.
  3. Check `watchlistRepository.existsByUserIdAndTmdbMovieId(userId, tmdbMovieId)` (and catch `DataIntegrityViolationException` for concurrent requests) → return `409 Conflict` (`WATCHLIST_ALREADY_EXISTS`).
  4. Resolve movie metadata via `MovieService.getMovieDetail(tmdbMovieId)` (hits short-TTL Caffeine cache if already loaded from detail page, or fetches TMDB once) to verify movie exists (`404` if absent) and capture minimal display snapshot (`movie_title`, `poster_path`, `release_year`).
  5. Persist row and return `201 Created` `WatchlistItemDto`.
- **Listing Watchlist (`GET /api/v1/users/me/watchlist?page=1&size=20`):**
  - Query `findByUserIdOrderByCreatedAtDesc(userId, pageable)` (`page >= 1`, `1 <= size <= 50`).
  - Returns `PagedResponse<WatchlistItemDto>` without extra TMDB calls per item.
- **Checking Status (`GET /api/v1/users/me/watchlist/{tmdbMovieId}/status`):**
  - Returns `{ "tmdbMovieId": ..., "inWatchlist": true|false }` for the detail-page toggle.
- **Removing a Movie (`DELETE /api/v1/users/me/watchlist/{tmdbMovieId}`):**
  - Execute `deleteByUserIdAndTmdbMovieId(userId, tmdbMovieId)`.
  - If deleted row count == `0`, return `404 Not Found` (`WATCHLIST_ITEM_NOT_FOUND`). Else return `204 No Content`.

### 2.2 Frontend (`/watchlist` & Detail Page Toggle)
- **`WatchlistButton` component** on `/movies/[id]`:
  - If unauthenticated: clicking opens prompt/redirects to `/login?next=/movies/{id}`.
  - If authenticated: queries `GET /users/me/watchlist/{id}/status`, toggles optimistic/loading state on Add/Remove with accessible `aria-pressed` and toast/inline feedback.
- **`/watchlist` (`app/watchlist/page.tsx`):**
  - Protected view: redirects unauthenticated visitors to `/login?next=/watchlist`.
  - Displays saved movie cards with poster (or fallback), title, release year, quick-remove button, pagination, empty state ("Your watchlist is empty — Explore movies"), and error retry state.

---

## 3. Interfaces

- `GET /api/v1/users/me/watchlist?page=1&size=20` → `200 OK` `PagedResponse<WatchlistItemDto>`
- `POST /api/v1/users/me/watchlist` (`{ "tmdbMovieId": 550 }`) → `201 Created` `WatchlistItemDto`
- `GET /api/v1/users/me/watchlist/{tmdbMovieId}/status` → `200 OK` `{ "tmdbMovieId": 550, "inWatchlist": true }`
- `DELETE /api/v1/users/me/watchlist/{tmdbMovieId}` → `204 No Content`

*(Full schemas in [docs/architecture/openapi.yaml](file:///Users/themacstore/Downloads/movie-website-project/docs/architecture/openapi.yaml).)*

---

## 4. Data Changes

Flyway migration `V3__create_watchlist_items_table.sql` (detailed in [docs/architecture/DATABASE-ERD.md](file:///Users/themacstore/Downloads/movie-website-project/docs/architecture/DATABASE-ERD.md)).

---

## 5. Edge Cases & Error Handling

| Case | Expected behaviour |
|------|--------------------|
| Anonymous request to any watchlist endpoint | `401 Unauthorized` |
| Duplicate `POST` for already-saved `tmdbMovieId` | `409 Conflict` (`WATCHLIST_ALREADY_EXISTS`), single row in DB |
| `POST` with nonexistent `tmdbMovieId` on TMDB | `404 Not Found` (`MOVIE_NOT_FOUND`), nothing saved |
| `POST` when TMDB is unavailable | `502`/`503`, nothing saved |
| Extra `userId` parameter passed in query/JSON body | Ignored (or rejected by DTO schema); authenticated principal always used |
| `DELETE` for movie not in current user's watchlist (even if in another user's) | `404 Not Found`, other user's data untouched |
| Missing `posterPath` or `releaseYear` | Stored as `NULL`; UI renders clean fallback card |

---

## 6. Acceptance Criteria → Test Cases

| Criterion (Given / When / Then) | TC ID | Type (unit / integration / e2e / manual) |
|---------------------------------|-------|------------------------------------------|
| Given authenticated user and valid movie ID, when `POST /users/me/watchlist` runs, then entry + snapshot saved | TC-034 | integration |
| Given movie already in user's watchlist, when `POST` runs again, then `409` returns with no duplicate row | TC-035 | integration |
| Given anonymous visitor, when any watchlist endpoint is called, then `401` returns | TC-036 | integration |
| Given user with saved movies, when `GET /users/me/watchlist` runs (even with forged `userId`), then only own items return | TC-037 | integration |
| Given owner vs non-owner, when `DELETE /users/me/watchlist/{id}` runs, then `204` for owner and `404` for non-owner | TC-038 | integration |
| Given signed-in browser user, when toggling watchlist on detail page and managing `/watchlist`, then state persists and updates | TC-039 | e2e |

---

## 7. Security / Performance Notes

- Minimal snapshot fields (`movie_title`, `poster_path`, `release_year`) eliminate N+1 TMDB requests on `/watchlist` while keeping TMDB image loading directly from `image.tmdb.org` with site-wide attribution.
- Composite index `idx_watchlist_user_created` optimizes newest-first paginated queries.

---

## 8. Files Expected to Change

- `backend/src/main/resources/db/migration/V3__create_watchlist_items_table.sql`
- `backend/src/main/java/com/moviewebsite/api/watchlist/**`
- `backend/src/test/java/com/moviewebsite/api/watchlist/**`
- `frontend/src/app/watchlist/page.tsx`
- `frontend/src/components/watchlist/**`
- `frontend/src/lib/watchlist-api.ts`
- `frontend/src/types/watchlist.ts`

---

## 9. Open Questions

None.

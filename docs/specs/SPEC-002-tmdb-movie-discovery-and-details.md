# SPEC-002: TMDB Integration, Movie Discovery, Search, Genre Filtering, and Details

> **Implements:** FR-001, FR-002, FR-003, FR-012, NFR-003, NFR-004, NFR-005
> **Author / role:** AI architect / architect
> **Status:** Approved
> **Last Updated:** 2026-12-07

---

## 1. Summary

Implements server-side TMDB API integration with explicit HTTP timeouts, short-TTL Caffeine caching, and resilient error mapping, exposing public REST endpoints and dark cinematic Next.js pages for the four homepage collections (`trending`, `popular`, `top-rated`, `upcoming`), title search, genre browsing/filtering/sorting, and movie details (including cast and official YouTube trailers).

---

## 2. Design

### 2.1 Backend TMDB Client Adapter (`movie` module)
- **Transport:** Spring `RestClient` configured with `SimpleClientHttpRequestFactory` or `JdkClientHttpRequestFactory` (`connectTimeout = 3s`, `readTimeout = 5s`), sending TMDB v3 `api_key` (or v4 Bearer `TMDB_READ_ACCESS_TOKEN`) strictly from server-side config.
- **Short-TTL Caching (`CaffeineCacheManager`):**
  - `tmdb-collections`: TTL `10 minutes`, max `100` entries (key: `type + ":" + page`).
  - `tmdb-genres`: TTL `24 hours`, max `5` entries.
  - `tmdb-discover`: TTL `5 minutes`, max `200` entries (key: `genreId + ":" + year + ":" + sortBy + ":" + page`).
  - `tmdb-movie-details`: TTL `15 minutes`, max `500` entries (key: `tmdbMovieId`).
  - `tmdb-search`: TTL `2 minutes`, max `200` entries (key: `normalizedQuery + ":" + year + ":" + page`).
- **TMDB Endpoint Mapping:**
  - `trending` → TMDB `/trending/movie/week`
  - `popular` → TMDB `/movie/popular`
  - `top-rated` → TMDB `/movie/top_rated`
  - `upcoming` → TMDB `/movie/upcoming`
  - `search` → TMDB `/search/movie` (`include_adult=false`)
  - `genres` → TMDB `/genre/movie/list`
  - `discover` → TMDB `/discover/movie` (`include_adult=false`)
  - `details` → TMDB `/movie/{id}?append_to_response=credits,videos` (extracts core fields, top `12` cast members ordered by `order`, and official `YouTube` `Trailer`/`Teaser` videos only).
- **Error Isolation:**
  - TMDB `404` → `MovieNotFoundException` → HTTP `404 Not Found`.
  - TMDB `429` → `UpstreamRateLimitException` → HTTP `503 Service Unavailable` (`Retry-After` if safe).
  - TMDB `5xx` / timeout / malformed JSON → `UpstreamProviderException` → HTTP `502 Bad Gateway` with generic message `"Movie catalogue temporarily unavailable"`.

### 2.2 Frontend Discovery, Browse, Search & Detail Pages
- **`/` (`app/page.tsx`):**
  - Full-bleed **Hero Banner** showcasing the `#1` Trending movie (backdrop with dark gradient overlay, title, overview, rating badge, `View Details` CTA, `Watch Trailer` modal if trailer exists).
  - Four horizontal/responsive **Collection Carousels** (`Trending`, `Popular`, `Top Rated`, `Upcoming`) with `MovieCard` (rounded poster, lazy loading, fallback poster placeholder, rating pill, hover scale & title overlay) and `See all →` link to `/discover`.
- **`/discover` (`app/discover/page.tsx`):**
  - Interactive filter bar: Genre selector chips/dropdown (`GET /movies/genres`), Release Year selector, Sort selector (`Most Popular`, `Highest Rated`, `Newest Release`, `Highest Revenue`), Collection quick-tabs, responsive grid, pagination controls, loading skeletons, empty state, and retry button on failure.
- **`/search` (`app/search/page.tsx`):**
  - Search input (`maxLength=100`), optional year filter, paginated grid, clear "No movies found for '<query>'" empty state, and recoverable error state.
- **`/movies/[id]` (`app/movies/[id]/page.tsx`):**
  - Backdrop header, poster, title, tagline, release year, formatted runtime (`2h 14m`), genre badges (clickable links to `/discover?genreId=...`), TMDB rating + local review rating summary, overview.
  - **Trailer Modal:** Embeds `https://www.youtube-nocookie.com/embed/{videoKey}` only when `site == "YouTube"` and key matches `^[A-Za-z0-9_-]{6,20}$` (never embeds arbitrary URLs).
  - **Top Cast Strip:** Horizontal scrollable cast cards with profile image fallback, actor name, and character name.
  - **Watchlist Toggle** (`SPEC-004`) and **Reviews Section** (`SPEC-005`).

---

## 3. Interfaces

### Backend REST Endpoints (`/api/v1/movies`)
- `GET /api/v1/movies/collections/{type}?page=1` (`type` in `trending|popular|top-rated|upcoming`, `page` `1..500`) → `200 OK` `PagedResponse<MovieSummaryDto>`
- `GET /api/v1/movies/search?query={q}&year={y}&page=1` (`query` nonblank `1..100` chars, `year` optional `1888..2100`, `page` `1..500`) → `200 OK` `PagedResponse<MovieSummaryDto>`
- `GET /api/v1/movies/genres` → `200 OK` `List<GenreDto>` (`{ id, name }`)
- `GET /api/v1/movies/discover?genreId={g}&year={y}&sortBy={s}&page=1` (`sortBy` allowlist: `popularity.desc`, `vote_average.desc`, `primary_release_date.desc`, `revenue.desc`) → `200 OK` `PagedResponse<MovieSummaryDto>`
- `GET /api/v1/movies/{tmdbMovieId}` (`tmdbMovieId > 0`) → `200 OK` `MovieDetailDto`

*(Full JSON schemas defined in [docs/architecture/openapi.yaml](file:///Users/themacstore/Downloads/movie-website-project/docs/architecture/openapi.yaml).)*

---

## 4. Data Changes

None (TMDB metadata cached in memory with short TTL; no persistent TMDB catalogue tables).

---

## 5. Edge Cases & Error Handling

| Case | Expected behaviour |
|------|--------------------|
| Unsupported collection `{type}` | `400 Bad Request` (`INVALID_COLLECTION`) |
| Blank search query or `> 100` chars | `400 Bad Request` (`VALIDATION_ERROR`) |
| Unsupported `sortBy` value in `/discover` | `400 Bad Request` (`VALIDATION_ERROR`) |
| Non-numeric or `<= 0` `tmdbMovieId` | `400 Bad Request` (`VALIDATION_ERROR`) |
| Movie ID absent on TMDB | `404 Not Found` (`MOVIE_NOT_FOUND`); UI renders clean not-found page |
| Missing `posterPath`, `backdropPath`, `runtime`, `cast`, or `videos` | Nullable DTO fields returned; UI displays placeholder artwork / hides empty trailer button cleanly |
| Unsafe or non-YouTube trailer key from TMDB | Filtered out during backend mapping |
| TMDB timeout / `429` / `5xx` / malformed payload | `502` or `503` without stack trace or secrets; UI shows recoverable retry banner |

---

## 6. Acceptance Criteria → Test Cases

| Criterion (Given / When / Then) | TC ID | Type (unit / integration / e2e / manual) |
|---------------------------------|-------|------------------------------------------|
| Given valid collection type, when `GET /movies/collections/{type}` is called, then paginated summaries return | TC-009 | integration |
| Given invalid collection type, when `GET /movies/collections/foo` is called, then `400` returns | TC-010 | integration |
| Given home page loads, when collections succeed/empty/fail, then cards, skeletons, empty, and retry states render | TC-011 | unit / e2e |
| Given valid/blank/overlong search query, when `GET /movies/search` is called, then results or `400` return | TC-012 | integration |
| Given search page, when user searches with results/empty/error, then appropriate UI state renders | TC-013 | e2e |
| Given genres requested, when `GET /movies/genres` is called, then genres return and cache hits on repeat | TC-014 | integration |
| Given genre/year/sort params, when `GET /movies/discover` is called, then filtered/sorted results return and invalid sort returns `400` | TC-015 | integration |
| Given valid `tmdbMovieId`, when `GET /movies/{id}` is called, then metadata, cast, and YouTube trailer return | TC-016 | integration |
| Given invalid (`<=0`) or nonexistent `tmdbMovieId`, when `GET /movies/{id}` is called, then `400` or `404` returns | TC-017 | integration |
| Given movie detail missing optional fields, when page renders, then detail page displays without crashing | TC-018 | unit / e2e |
| Given TMDB timeout/`429`/`5xx`/malformed JSON, when backend calls TMDB, then safe `502`/`503` returns without secrets | TC-019 | integration |
| Given repeated identical collection/detail requests within TTL, when requested, then TMDB is called once | TC-020 | unit / integration |

---

## 7. Security / Performance Notes

- `TMDB_API_KEY` / `TMDB_READ_ACCESS_TOKEN` never serialized into HTTP responses or logs.
- Use `vote_count.gte=50` when `sortBy=vote_average.desc` on `/discover` (optional sensible TMDB filter—or document exact TMDB query params) so obscure 1-vote titles do not flood top-rated results.
- Sanitize/escape all text rendered in React (standard JSX escaping; never `dangerouslySetInnerHTML` on TMDB overviews).

---

## 8. Files Expected to Change

- `backend/src/main/java/com/moviewebsite/api/movie/**`
- `backend/src/test/java/com/moviewebsite/api/movie/**`
- `frontend/src/app/page.tsx`
- `frontend/src/app/discover/page.tsx`
- `frontend/src/app/search/page.tsx`
- `frontend/src/app/movies/[id]/page.tsx`
- `frontend/src/components/movies/**`
- `frontend/src/types/movie.ts`
- `frontend/src/lib/movies-api.ts`
- `frontend/tests/**`

---

## 9. Open Questions

None.

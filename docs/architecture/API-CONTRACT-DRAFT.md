# API Contract — Updated Draft Outline

> This is an endpoint planning aid aligned with owner decisions (`PD-001`–`PD-012`). Final request/response schemas, headers, and status codes will be locked in `SPEC-###` documents and OpenAPI.

Proposed base path: `/api/v1`

| Area | Proposed endpoint | Access | Purpose |
|------|-------------------|--------|---------|
| Health | `GET /health` | Public | Health/readiness check (no internal details) |
| Movies | `GET /movies/collections/{collection}` | Public | Browse `trending`, `popular`, `top-rated`, `upcoming` (`page`) |
| Movies | `GET /movies/search?query=...&year=...&page=...` | Public | Search movie metadata by title |
| Movies | `GET /movies/discover?genreId=...&year=...&sortBy=...&page=...` | Public | Browse/filter by genre & year with allowlisted sorting |
| Movies | `GET /movies/genres` | Public | List official TMDB movie genres |
| Movies | `GET /movies/{tmdbMovieId}` | Public | Movie detail, genres, cast, and trailer video metadata |
| Auth | `POST /auth/register` | Public | Create account (`email`, `displayName`, `password`) |
| Auth | `POST /auth/login` | Public | Authenticate (rate-limited), set HttpOnly access & refresh cookies |
| Auth | `POST /auth/refresh` | Refresh cookie + CSRF | Rotate DB-backed refresh token and issue fresh access JWT cookie |
| Auth | `POST /auth/logout` | Authenticated + CSRF | Revoke DB refresh token and clear auth cookies |
| User | `GET /users/me` | Authenticated | Current user profile (`id`, `email`, `displayName`, `role`) |
| Watchlist | `GET /users/me/watchlist?page=...&size=...` | Authenticated | List own paginated watchlist (newest first, with minimal display snapshots) |
| Watchlist | `POST /users/me/watchlist` | Authenticated + CSRF | Add movie (`{ tmdbMovieId }`) |
| Watchlist | `GET /users/me/watchlist/{tmdbMovieId}/status` | Authenticated | Check whether a movie is in own watchlist |
| Watchlist | `DELETE /users/me/watchlist/{tmdbMovieId}` | Authenticated + CSRF | Remove movie from own watchlist |
| Reviews | `GET /movies/{tmdbMovieId}/reviews?page=...&size=...` | Public | List public movie reviews & aggregate rating (`1–5` scale) |
| Reviews | `POST /movies/{tmdbMovieId}/reviews` | Authenticated + CSRF | Create review (`rating: 1..5`, optional `content`; max 1 per user/movie) |
| Reviews | `PATCH /reviews/{reviewId}` | Owner + CSRF | Edit own review |
| Reviews | `DELETE /reviews/{reviewId}` | Owner + CSRF | Delete own review |

## Contract rules to define in SPEC

- Use DTOs; never expose persistence entities or user email addresses in public review DTOs.
- Validate positive numeric `tmdbMovieId` (`> 0`), string lengths (`query <= 100`, `content <= 2000`), and allowlisted `sortBy` / `collection` values.
- Define standard error response shape (`timestamp`, `status`, `code`, `message`, `fieldErrors`, `path`).
- Define pagination metadata (`items`, `page`, `size`, `totalItems`, `totalPages`).
- Define HttpOnly Secure cookie attributes (`HttpOnly`, `Secure`, `SameSite`) and CSRF protection header/cookie mechanism.
- Enforce ownership server-side from the authenticated principal.
- Map TMDB upstream errors (`429`, `5xx`, timeouts) to clean `502`/`503` application responses without leaking secrets or stack traces.

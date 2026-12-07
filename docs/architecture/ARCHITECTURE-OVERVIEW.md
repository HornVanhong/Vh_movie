# Architecture Overview — Updated Direction

> Status: Aligned with owner decisions (`PD-001`–`PD-012`); detailed implementation contracts belong in SPEC documents after final requirements approval.

## 1. System context

```text
Browser (Next.js App Router, Tailwind CSS, shadcn/ui, Lucide)
  |
  | HTTPS / JSON REST (/api/v1) + HttpOnly Secure Cookies + CSRF
  v
Next.js Frontend (Vercel)
  |
  | HTTPS / JSON REST (/api/v1)
  v
Spring Boot 3 / Java 21 Backend (Railway / Portable Docker)
  |                 \
  | JPA + Flyway     \ HTTPS API (Server-side API key + short-TTL cache)
  v                    v
PostgreSQL 16         TMDB API
```

The browser must never receive server-side TMDB credentials. The backend is the authority for user identity, authorization, validation, and persistence.

## 2. Repository layout target

```text
frontend/                 Next.js App Router (TypeScript, Tailwind, shadcn/ui, Lucide)
  src/app/                Pages & layouts (English-only MVP)
  src/components/         Reusable cinematic UI components
  src/lib/                API client, CSRF/cookie helpers, formatters
  src/types/              Shared TypeScript contracts
backend/                  Spring Boot 3 + Java 21 (Maven)
  src/main/java/          Java source (com.moviewebsite.api.*)
  src/main/resources/     application YAML & Flyway SQL migrations (db/migration/)
  src/test/java/          JUnit 5, Spring Boot Test, Testcontainers, WireMock tests
docs/
  requirements/           BRD, PRD, FRD, PRODUCT-DECISIONS
  architecture/           Architecture overview & API contract draft
  specs/                  Approved technical specifications (SPEC-###)
  tests/                  Test plan (TC-###)
  verify/                 Verification reports
docker-compose.yml        Local PostgreSQL + backend/frontend orchestration
```

## 3. Frontend responsibilities

- Page routing and responsive layouts (mobile, tablet, desktop) with dark cinematic design.
- Movie discovery (Trending, Popular, Top Rated, Upcoming), genre browse/filter/sort, title search, and detail views (metadata, cast, legitimate trailer embeds).
- Account registration/login/logout forms and authenticated user experiences.
- Watchlist and public/owned review interaction.
- Loading skeletons, empty states, recoverable error states, keyboard accessibility, and TMDB attribution footer.
- Typed API client; never include TMDB secrets or trust client-side authorization alone.

## 4. Backend responsibilities

- REST API under `/api/v1` with OpenAPI documentation.
- Authentication via HttpOnly Secure cookies (short-lived JWT access token + DB-backed rotating refresh token), CSRF protection, and login rate limiting.
- Role-aware security model (`USER` active in MVP; `ADMIN` supported in schema/security model for post-MVP admin dashboard).
- DTO validation and consistent error responses (`@RestControllerAdvice`).
- User, watchlist (with minimal display snapshots), and 1–5 star review business logic with server-side ownership checks.
- PostgreSQL persistence and Flyway versioned migrations (`ddl-auto=validate`).
- TMDB integration with explicit timeouts, short-TTL server-side caching, rate-limit handling, and error mapping.
- Portable Docker containerization (Railway + PostgreSQL, easily portable to a VPS).

## 5. Proposed backend modules

- `auth`: registration, login, refresh rotation, logout/revocation, rate limiting.
- `user`: current-user profile (`GET /users/me`) and future-ready role support.
- `movie`: TMDB client adapter, short-TTL cache, collections, search, genre discover/filter/sort, movie details/cast/videos.
- `watchlist`: authenticated user's saved movie associations with minimal display snapshots.
- `review`: public review listing + aggregate rating, and authenticated 1–5 star review create/edit/delete (1 per user per movie).
- `common`: configuration, security/CORS/CSRF setup, centralized exception handling, pagination, validation.

## 6. Proposed data model

- `users` (`id`, `email`, `display_name`, `password_hash`, `role`, `status`, `created_at`, `updated_at`)
- `refresh_tokens` (`id`, `user_id`, `token_hash`, `family_id`, `expires_at`, `revoked_at`, `created_at`)
- `watchlist_items` (`id`, `user_id`, `tmdb_movie_id`, `movie_title`, `poster_path`, `release_year`, `created_at`)
- `reviews` (`id`, `user_id`, `tmdb_movie_id`, `rating`, `content`, `created_at`, `updated_at`)

## 7. API & security conventions to finalize in SPEC

- Base path: `/api/v1`
- JSON request and response bodies using DTOs (never expose JPA entities).
- Consistent error envelope with field-level validation details.
- Pagination (`page`, `size`) and allowlisted sorting parameters.
- Explicit HTTP status codes (`200`, `201`, `204`, `400`, `401`, `403`, `404`, `409`, `429`, `502`/`503`).
- HttpOnly, `Secure`, `SameSite` cookies + CSRF token strategy and CORS allowlist for Vercel/local origins.

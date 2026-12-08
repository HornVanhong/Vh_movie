# SPEC-003: Authentication, HttpOnly Cookie Sessions, Refresh Rotation, and CSRF

> **Implements:** FR-004, FR-005, FR-006, FR-014, FR-015, NFR-001, NFR-002, NFR-005
> **Author / role:** AI architect / architect
> **Status:** Approved
> **Last Updated:** 2026-12-07
> **Amended by:** SPEC-006 (2026-12-08) — request authentication now uses the stored user status and role (SPEC-006 §2.1).

---

## 1. Summary

Implements email/password registration and authentication backed by PostgreSQL (`users`, `refresh_tokens`), BCrypt password hashing, login rate limiting, short-lived JWT access tokens + DB-backed rotating opaque refresh tokens stored in `HttpOnly`, `Secure`, `SameSite=Lax` cookies, CSRF protection via `CookieCsrfTokenRepository`, and `GET /api/v1/users/me`.

---

## 2. Design

### 2.1 Password Hashing & User Model (`users`)
- Passwords hashed with `BCryptPasswordEncoder` (strength `12`).
- Emails normalized (`trim().toLowerCase(Locale.ROOT)`) before uniqueness checks and persistence.
- `users.role` defaults to `'USER'`; `'ADMIN'` is supported in the schema and `GrantedAuthority` (`ROLE_USER`, `ROLE_ADMIN`) for future post-MVP admin endpoints without exposing any admin routes in MVP.

### 2.2 Cookie & Token Architecture
- **Access Token Cookie (`access_token`):**
  - Signed JWT (`HS256` with `>= 256-bit` `JWT_SECRET` env var), TTL `15 minutes`.
  - Claims: `sub` (`user.id`), `role` (`user.role`), `iat`, `exp`, `jti`.
  - Attributes: `HttpOnly=true`, `Secure=${COOKIE_SECURE}` (`true` in production HTTPS, `false` only in local HTTP dev), `SameSite=Lax`, `Path=/api/v1`.
- **Refresh Token Cookie (`refresh_token`):**
  - Cryptographically random 256-bit opaque token (`SecureRandom`, Base64URL).
  - Stored in `refresh_tokens` only as a `SHA-256` hex digest (`token_hash`), TTL `14 days`, linked to a `family_id` (UUID).
  - Attributes: `HttpOnly=true`, `Secure=${COOKIE_SECURE}`, `SameSite=Lax`, `Path=/api/v1/auth`.
- **Token Rotation & Reuse Detection (`POST /api/v1/auth/refresh`):**
  1. Hash incoming `refresh_token` cookie with SHA-256 and look up in `refresh_tokens`.
  2. If missing or `expires_at < now()`, return `401` and clear cookies.
  3. If `revoked_at != null` (replay/theft detected!), immediately revoke all active tokens sharing `family_id`, clear cookies, and return `401 Unauthorized`.
  4. Otherwise, set `revoked_at = now()` on the current row, insert a new `refresh_tokens` row with the same `family_id`, and issue fresh `access_token` + `refresh_token` cookies.

### 2.3 CSRF Protection
- Because browser API requests traverse Next.js `/api/v1/*` proxy on the same origin with `SameSite=Lax` cookies, all mutating cookie-authenticated endpoints (`POST`, `PATCH`, `DELETE`, `PUT`) require a valid CSRF token:
  - Spring Security `CookieCsrfTokenRepository` sets a readable `XSRF-TOKEN` cookie (`HttpOnly=false`, `Secure=${COOKIE_SECURE}`, `SameSite=Lax`, `Path=/`).
  - Frontend `api-client.ts` reads `XSRF-TOKEN` cookie and sends it in header `X-CSRF-TOKEN` (or `X-XSRF-TOKEN`).
  - `GET /api/v1/auth/csrf` (or initial `GET /api/v1/users/me` / `GET /api/v1/health`) ensures the CSRF cookie is minted cleanly for SPA clients; `POST /auth/register` and `POST /auth/login` may either require CSRF (after bootstrap GET) or validate `XSRF-TOKEN` consistently across all mutations. Specifying `GET /api/v1/auth/csrf` + requiring `X-CSRF-TOKEN` on all state-changing routes (including `/auth/*` once client fetches CSRF cookie, or exempting only anonymous login/register while enforcing CSRF on `/auth/refresh`, `/auth/logout`, watchlist, and reviews) gives clean ergonomics; **decision in SPEC:** require `X-CSRF-TOKEN` on all `POST`/`PATCH`/`DELETE` except `POST /auth/login` and `POST /auth/register` (which carry no pre-existing authenticated session), OR enforce uniformly via `GET /api/v1/auth/csrf`. Exempting only unauthenticated `/auth/login` and `/auth/register` while strictly enforcing CSRF on `/auth/refresh`, `/auth/logout`, `/users/**`, `/movies/*/reviews`, and `/reviews/*` is standard and avoids login-flow friction if cookies were cleared.

### 2.4 Login Rate Limiting
- In-memory sliding/fixed-window rate limiter (Caffeine cache keyed by `clientIp + ":" + normalizedEmail` and `clientIp` fallback):
  - Max `5` failed login attempts per `15 minutes` window.
  - Exceeding limit returns `429 Too Many Requests` (`RATE_LIMIT_EXCEEDED`).
  - Successful login resets the counter for that key.
  - Behind Next.js/Railway proxies, configure `server.forward-headers-strategy=framework` so trusted proxy headers resolve client IP safely.

### 2.5 Frontend Auth Pages & Session Context
- `/login` (`app/login/page.tsx`): email + password form, inline validation, error alert, redirect to `next` query param (validated relative path only to prevent open redirect!).
- `/register` (`app/register/page.tsx`): display name, email, password + confirm password, inline validation.
- `/account` (`app/account/page.tsx`): protected route showing `displayName`, `email`, `role`, and Sign Out button.
- `AuthProvider`: hydrates current user via `GET /api/v1/users/me` on mount; on `401` from a protected call, transparently attempts one `POST /api/v1/auth/refresh` retry before logging out client state.

---

## 3. Interfaces

- `POST /api/v1/auth/register` → `201 Created` `UserProfileDto`
- `POST /api/v1/auth/login` → `200 OK` `UserProfileDto` (+ `Set-Cookie: access_token`, `refresh_token`, `XSRF-TOKEN`)
- `POST /api/v1/auth/refresh` → `200 OK` `UserProfileDto` (+ rotated `Set-Cookie` headers)
- `POST /api/v1/auth/logout` → `204 No Content` (revokes refresh token, clears cookies)
- `GET /api/v1/users/me` → `200 OK` `UserProfileDto` (`{ id, email, displayName, role }`)

*(Full schemas in [docs/architecture/openapi.yaml](file:///Users/themacstore/Downloads/movie-website-project/docs/architecture/openapi.yaml).)*

---

## 4. Data Changes

Flyway migrations `V1__create_users_table.sql` and `V2__create_refresh_tokens_table.sql` (detailed in [docs/architecture/DATABASE-ERD.md](file:///Users/themacstore/Downloads/movie-website-project/docs/architecture/DATABASE-ERD.md)).

---

## 5. Edge Cases & Error Handling

| Case | Expected behaviour |
|------|--------------------|
| Register with uppercase/spaced email (`" User@Example.com "`) | Normalized to `"user@example.com"`; duplicate check applies to normalized value |
| Register with existing email | `409 Conflict` (`EMAIL_ALREADY_EXISTS`) |
| Register with password `< 8` or `> 128` chars | `400 Bad Request` with field error |
| Login with wrong password or nonexistent email | Identical generic `401 Unauthorized` (`INVALID_CREDENTIALS`) |
| Login with `SUSPENDED` account | `403 Forbidden` or generic `401` without leaking details |
| Refresh with expired or missing cookie | `401 Unauthorized`, auth cookies cleared |
| Refresh with previously rotated (revoked) token | Revoke all tokens in `family_id`, clear cookies, return `401` |
| Logout called when already logged out | `204 No Content`, cookies cleared idempotently |
| Missing/invalid `X-CSRF-TOKEN` on protected `POST`/`PATCH`/`DELETE` | `403 Forbidden` |
| `next` redirect parameter pointing to external URL (`https://evil.com`) | Ignored; fallback to `/` |

---

## 6. Acceptance Criteria → Test Cases

| Criterion (Given / When / Then) | TC ID | Type (unit / integration / e2e / manual) |
|---------------------------------|-------|------------------------------------------|
| Given unused valid details, when `POST /auth/register` runs, then `USER` created with BCrypt hash | TC-021 | integration |
| Given duplicate case-insensitive email, when `POST /auth/register` runs, then `409 Conflict` returns | TC-022 | integration |
| Given invalid email/name/password, when `POST /auth/register` runs, then `400` field errors return | TC-023 | integration |
| Given valid credentials, when `POST /auth/login` runs, then HttpOnly/SameSite cookies set & hashed refresh token stored | TC-024 | integration |
| Given invalid credentials, when `POST /auth/login` runs, then generic `401` returns | TC-025 | integration |
| Given 6th failed login within 15 min, when `POST /auth/login` runs, then `429` returns | TC-026 | integration |
| Given valid refresh cookie, when `POST /auth/refresh` runs, then old token revoked & new tokens issued | TC-027 | integration |
| Given replayed revoked refresh cookie, when `POST /auth/refresh` runs, then entire token family revoked & `401` returns | TC-028 | integration |
| Given authenticated user, when `POST /auth/logout` runs, then refresh token revoked & cookies cleared | TC-029 | integration |
| Given cookie-auth `POST`/`PATCH`/`DELETE` missing valid `X-CSRF-TOKEN`, when called, then `403` returns | TC-030 | integration |
| Given authenticated vs anonymous caller, when `GET /users/me` runs, then `200` safe DTO or `401` returns | TC-031 | integration |
| Given auth requests and errors, when logs/responses are inspected, then no passwords/secrets/raw tokens appear | TC-032 | unit / integration |
| Given browser user, when registering, logging in, refreshing page, and logging out, then full flow succeeds | TC-033 | e2e |

---

## 7. Security / Performance Notes

- Validate `JWT_SECRET` length (`>= 32` bytes) at startup; reject weak defaults in non-dev profiles.
- Validate `next` URL parameter on `/login` and `/register` so only local paths starting with `/` (and not `//`) are used for post-auth redirects.

---

## 8. Files Expected to Change

- `backend/src/main/resources/db/migration/V1__create_users_table.sql`
- `backend/src/main/resources/db/migration/V2__create_refresh_tokens_table.sql`
- `backend/src/main/java/com/moviewebsite/api/auth/**`
- `backend/src/main/java/com/moviewebsite/api/user/**`
- `backend/src/test/java/com/moviewebsite/api/auth/**`
- `backend/src/test/java/com/moviewebsite/api/user/**`
- `frontend/src/app/login/page.tsx`
- `frontend/src/app/register/page.tsx`
- `frontend/src/app/account/page.tsx`
- `frontend/src/components/auth/**`
- `frontend/src/context/auth-context.tsx`
- `frontend/src/lib/auth-api.ts`
- `frontend/src/types/auth.ts`

---

## 9. Open Questions

None.

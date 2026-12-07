# SPEC-001: Platform Architecture, Database Baseline, Proxy, and UI Shell

> **Implements:** NFR-001, NFR-003, NFR-004, NFR-005
> **Author / role:** AI architect / architect
> **Status:** Approved
> **Last Updated:** 2026-12-07

---

## 1. Summary

Establishes the cross-cutting full-stack platform foundation: separated `frontend/` (Next.js App Router, TypeScript, Tailwind CSS, `shadcn/ui`, Lucide) and `backend/` (Java 21, Spring Boot 3, PostgreSQL 16, Flyway) applications, Docker Compose local development, Next.js `/api/v1/*` proxy/rewrite to the Spring Boot origin, standardized JSON error responses, security headers, and the dark cinematic UI shell with TMDB attribution.

---

## 2. Design

### 2.1 Application & Hosting Topology
- **Local Development (`docker-compose.yml`):**
  - `postgres` (`postgres:16-alpine`) on port `5432`, healthchecked with persistent volume.
  - `backend` (Spring Boot 3 on port `8080`), configurable via `.env`.
  - `frontend` (Next.js on port `3000`) proxying `/api/v1/*` to `BACKEND_INTERNAL_URL` (e.g., `http://localhost:8080` or `http://backend:8080`).
- **Production (Vercel + Railway, portable to VPS):**
  - **Vercel** hosts `frontend/` and proxies `/api/v1/:path*` to `${BACKEND_ORIGIN}/api/v1/:path*` using Next.js `rewrites()` (or a thin Next.js Route Handler pass-through if custom header/cookie forwarding requires it—verified in Phase 3 smoke tests).
  - **Railway** runs the containerized `backend/` (`Dockerfile` multi-stage Eclipse Temurin 21 JRE build) and managed PostgreSQL 16, with `PORT` and `DATABASE_URL` / `SPRING_DATASOURCE_*` env vars.
  - **VPS Portability:** All host-specific URLs, cookie `Secure` flags (`COOKIE_SECURE=true|false`), and database connection strings are 100% environment-driven—zero Railway-only SDKs.

### 2.2 Backend Cross-Cutting Components (`com.moviewebsite.api`)
- `common/error/GlobalExceptionHandler`: `@RestControllerAdvice` mapping validation, auth, ownership, conflict, rate-limit, and upstream TMDB exceptions into a consistent `ErrorResponse` DTO without stack traces.
- `common/dto/ErrorResponse` & `common/dto/PagedResponse<T>`: shared immutable Java records.
- `config/SecurityConfig`: stateless Spring Security filter chain (`SessionCreationPolicy.STATELESS`), custom `JwtAuthenticationFilter` reading the `access_token` cookie, CSRF protection via `CookieCsrfTokenRepository` (with `XSRF-TOKEN` / `X-CSRF-TOKEN` header validation on mutating cookie-authenticated endpoints), and explicit public vs authenticated route rules.
- `config/OpenApiConfig`: `springdoc-openapi` exposing `/v3/api-docs` and `/swagger-ui` (disabled or restricted in production via profile property if desired).
- `common/health/HealthController`: `GET /api/v1/health` returning `{ "status": "UP", "timestamp": "..." }`.

### 2.3 Frontend Cross-Cutting Components (`frontend/src`)
- **Design System:** Dark cinematic surfaces (`bg-zinc-950` `#09090B`, card surfaces `bg-zinc-900/80` `#111114`, crisp crimson accent `#E50914` / `red-600`, neutral borders `border-zinc-800`, smooth `transition-transform duration-300` card hover states).
- **Global Shell (`app/layout.tsx`):**
  - Sticky `Navbar`: brand logo, links (`Home`, `Discover`, `Watchlist` when signed in), accessible search bar, auth menu (`Sign In` / `Register` or user dropdown with `Account` & `Sign Out`), mobile drawer.
  - `Footer`: TMDB attribution notice (*"This website uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB."* — TMDB API Terms §3 wording, adopted by owner decision D-1 / `OQ-FRD-009` on 2026-12-07; previously the TMDB FAQ wording) + TMDB SVG logo asset complying with TMDB brand guidelines.
  - Global `loading.tsx`, `error.tsx` (with retry button), and `not-found.tsx`.
- **API Client (`lib/api-client.ts`):** Browser requests target relative `/api/v1/...` (same-origin through Next.js rewrite/proxy), automatically sending cookies (`credentials: 'include'`) and attaching the `X-CSRF-TOKEN` header on `POST`/`PATCH`/`DELETE` requests. Server Components fetch `BACKEND_ORIGIN/api/v1/...` directly for public catalogue SSR without exposing secrets.

---

## 3. Interfaces

### Standard Error Envelope (`ErrorResponse`)
```json
{
  "timestamp": "2026-12-07T09:00:00Z",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "Request validation failed",
  "path": "/api/v1/auth/register",
  "fieldErrors": [
    { "field": "email", "message": "must be a well-formed email address" }
  ]
}
```

### Standard Pagination Envelope (`PagedResponse<T>`)
```json
{
  "items": [],
  "page": 1,
  "size": 20,
  "totalItems": 0,
  "totalPages": 0
}
```

### Health Endpoint
- `GET /api/v1/health` → `200 OK`: `{ "status": "UP", "timestamp": "2026-12-07T09:00:00Z" }`

---

## 4. Data Changes

See [docs/architecture/DATABASE-ERD.md](file:///Users/themacstore/Downloads/movie-website-project/docs/architecture/DATABASE-ERD.md) for the complete ERD and Flyway migration scripts (`V1`–`V4`). Each domain SPEC owns its respective migration:
- `V1`, `V2` owned by `SPEC-003`
- `V3` owned by `SPEC-004`
- `V4` owned by `SPEC-005`
- Baseline Flyway configuration + `ddl-auto=validate` owned by `SPEC-001`.

---

## 5. Edge Cases & Error Handling

| Case | Expected behaviour |
|------|--------------------|
| Malformed JSON request body | `400 Bad Request` with `code: "MALFORMED_REQUEST"`, no stack trace |
| Unknown route under `/api/v1/*` | `404 Not Found` with standard `ErrorResponse` |
| Unhandled internal exception | `500 Internal Server Error` with generic message; exception logged server-side without secrets/PII |
| Missing `TMDB_API_KEY` at backend startup | Fail fast or return safe `503 Service Unavailable` for TMDB calls without leaking key names/values to client |
| Proxy forwarding `Set-Cookie` headers | Next.js proxy preserves `Set-Cookie` (`HttpOnly`, `SameSite=Lax`, `Secure`) without stripping or logging |
| Built frontend bundle inspection | Zero `TMDB_*` or `JWT_*` secrets present in `.next/static` or client JS |

---

## 6. Acceptance Criteria → Test Cases

| Criterion (Given / When / Then) | TC ID | Type (unit / integration / e2e / manual) |
|---------------------------------|-------|------------------------------------------|
| Given backend starts, when `GET /api/v1/health` is requested, then `200 OK` returns without internal details | TC-001 | integration |
| Given an empty PostgreSQL 16 Testcontainer, when Flyway runs `V1`–`V4` and Hibernate validates, then startup succeeds cleanly | TC-002 | integration |
| Given malformed JSON or validation failure, when submitted to `/api/v1/*`, then structured `ErrorResponse` returns without stack trace | TC-003 | integration |
| Given browser sends request to Next.js `/api/v1/*`, when proxied to backend, then cookies and `X-CSRF-TOKEN` pass through cleanly | TC-004 | integration |
| Given `next build` output, when client bundle is scanned, then no `TMDB_` or `JWT_` secrets exist | TC-005 | unit / script |
| Given `375px`, `768px`, and `1280px` viewports, when core pages render and are navigated by keyboard, then layout and focus rings work cleanly | TC-006 | e2e / manual |
| Given any page footer, when rendered, then TMDB attribution notice and logo display without claiming endorsement | TC-007 | unit / e2e |
| Given API response, when inspected, then security headers (`X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`) are present | TC-008 | integration |

---

## 7. Security / Performance Notes

- Environment secrets managed via `.env` (gitignored) and documented with placeholders in `.env.example`.
- `spring.jpa.open-in-view=false` enabled by default to avoid unexpected lazy DB queries during view serialization.
- `next/image` `remotePatterns` restricted strictly to `https://image.tmdb.org/t/p/**`.
- Sensitive headers (`Authorization`, `Cookie`, `Set-Cookie`, `X-CSRF-TOKEN`) and password fields excluded from HTTP/application logs.

---

## 8. Files Expected to Change

- `docker-compose.yml`
- `.env.example`
- `backend/pom.xml`, `backend/Dockerfile`, `backend/src/main/resources/application*.yml`
- `backend/src/main/java/com/moviewebsite/api/MovieWebsiteApplication.java`
- `backend/src/main/java/com/moviewebsite/api/common/**`
- `backend/src/main/java/com/moviewebsite/api/config/**`
- `backend/src/test/java/com/moviewebsite/api/common/**`
- `frontend/package.json`, `frontend/next.config.*`, `frontend/tailwind.config.*`, `frontend/tsconfig.json`
- `frontend/src/app/layout.tsx`, `frontend/src/app/globals.css`, `frontend/src/app/error.tsx`, `frontend/src/app/not-found.tsx`
- `frontend/src/components/layout/**`, `frontend/src/components/ui/**`
- `frontend/src/lib/api-client.ts`

---

## 9. Open Questions

None.

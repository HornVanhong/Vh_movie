# TMDB Data Retention Audit and Refresh Proposal (D-3)

> **Task:** CHORE-014 · **Owner decision:** D-3 (2026-12-07) · **Open question:** OQ-FRD-011
> **Status:** **Proposal — awaiting owner choice.** Nothing has been changed in code, schema or configuration.
> **Technical plan:** see `TMDB-RETENTION-REMEDIATION-PLAN.md` (CHORE-016) for files, migration, tests and risks for options I-B and W-A.
> **Rule:** TMDB API Terms of Use §1.C (last updated 2023-10-20): you must not "Cache, for longer than 6 months, any information obtained through or from TMDB or the TMDB APIs." §1.D: on termination you "must promptly delete or otherwise purge all TMDB Content, including any cached content."
> **Related rules:** §1.C also prohibits using "TMDB as an image hosting service" and making "derivatives of the TMDB APIs or TMDB Content".

## 1. Audit method

Facts were checked at commit `6873424`:
- Flyway migrations `V1`–`V4`
- `backend/src/main/resources/application.yml`
- `@Cacheable` usage in `MovieService`
- TMDB client logging
- `frontend/next.config.ts` and every `next/image` usage
- the `/api/v1` proxy route
- a search of the frontend for browser storage

A browser check confirmed how TMDB images are requested (§2, row I-1).

## 2. Inventory of TMDB-derived data

### Persistent (survives restarts)

| ID | Where | Field(s) | TMDB-derived? | Retention today | Assessment |
|----|-------|----------|---------------|-----------------|------------|
| P-1 | PostgreSQL `watchlist_items` (V3, SPEC-004) | `movie_title` (NOT NULL), `poster_path`, `release_year` | **Yes.** Snapshot copied from TMDB movie details when the user saves a movie. | **Unbounded.** Kept while the item stays saved, never refreshed. `created_at` is the only timestamp. | **Exceeds 6 months for any item saved longer than 6 months.** Needs a fix or written TMDB clarification. |
| P-2 | PostgreSQL `watchlist_items` | `tmdb_movie_id` | Identifier issued by TMDB | Unbounded | Unclear whether an ID counts as "information obtained from TMDB". The Terms do not mention IDs. **Ask TMDB (Q1).** |
| P-3 | PostgreSQL `reviews` (V4) | `tmdb_movie_id` | Identifier only. Rating and text are user-written. | Unbounded | Same question as P-2. Review content is user-owned and not TMDB content. |
| P-4 | **Next.js image optimizer disk cache** `.next/cache/images` on the frontend server | Resized, **re-encoded (WebP)** copies of TMDB posters, backdrops and profiles | **Yes** | `max(upstream Cache-Control max-age, minimumCacheTTL=60s)` per Next 15.5.29 `image-optimizer.js`. **No disk size cap** (`maximumDiskCacheSize: undefined`). How long stale files stay on disk was **not verified**. TMDB's upstream `max-age` was **not measured**. | **Risk on three counts:** (a) possible retention beyond 6 months; (b) VH Movie serves TMDB images from its own origin (`/_next/image?url=https://image.tmdb.org/...`), which is close to the "image hosting" prohibition; (c) re-encoding may be a "derivative". It also contradicts SPEC-004 §Notes, which says images load "directly from `image.tmdb.org`". |
| P-5 | Database backups (deployment phase, not yet defined) | Copies of P-1–P-3 | Yes | Not defined | Backup retention must stay at or under 6 months, or backups must exclude or expire snapshot columns. Decide in the deployment phase. |

### Transient (in memory, request, or browser)

| ID | Where | Field(s) | TMDB-derived? | Retention today | Assessment |
|----|-------|----------|---------------|-----------------|------------|
| T-1 | Backend Caffeine caches (in memory) | Collections, search, discover, details, genres | Yes | TTLs: collections 10 min, search 2 min, discover 5 min, details 15 min, genres 24 h. Lost on restart. | **Compliant.** |
| T-2 | Backend logs | Operation names and HTTP status only (`RestClientTmdbClient`) | No content | Per log policy | Compliant. Movie titles are not logged. |
| T-3 | Next.js `/api/v1` proxy | Pass-through, `cache: "no-store"` | Yes, in transit | None | Compliant |
| T-4 | Browser storage | none (no `localStorage`/`sessionStorage`/IndexedDB use found) | — | — | Compliant |
| T-5 | Browser HTTP cache of images | Controlled by response headers | Yes | Today these are VH Movie's `/_next/image` headers. With option I-B below they would be TMDB's own CDN headers. | Resolved by I-B |

## 3. Options

### 3.1 Watchlist snapshots (P-1)

| Option | Description | Pros | Cons / effort |
|--------|-------------|------|---------------|
| **W-A Refresh + hard expiry** (recommended) | Add `snapshot_refreshed_at` (Flyway next free Flyway version (expected `V7`; `V5` is taken by the admin portal, PD-022, and `V6` by the admin movie catalogue, PD-027), backfilled from `created_at`). When `/watchlist` is read, re-fetch snapshots older than **30 days** through the existing cached `getMovieDetail`, at most one page of 20. A daily scheduled job does the same for rows the user has not viewed. If a refresh keeps failing, at **150 days** (30-day safety margin) clear `poster_path`/`release_year` and keep only a minimal title. | Keeps the fast `/watchlist`. Every stored field is never older than 150 days. | `movie_title` must become nullable, or a neutral placeholder is used, if TMDB says even the title must expire. Needs a migration, a scheduler (`@Scheduled`), and tests. FR-008/SPEC-004 change. Medium effort. |
| W-B Store IDs only | Drop the snapshot columns. `/watchlist` resolves titles, posters and years at read time through the details cache. | Removes P-1 entirely and is the simplest compliance story. | Up to 20 upstream detail calls per uncached page (rate limit and latency). A failed TMDB call shows a degraded card. Migration drops columns. SPEC-004 change. Medium effort. |
| W-C Hard expiry only | Daily job nulls snapshot fields older than 150 days. The UI falls back to "Title unavailable". | Smallest change | Poor user experience for long-lived watchlists. Still needs a migration for nullability. |
| W-D Keep as is | Rely on written TMDB clarification that user-owned watchlist snapshots are acceptable | No work | **Not acceptable without written confirmation.** The owner has said not to ignore the restriction. |

### 3.2 Images (P-4)

| Option | Description | Pros | Cons / effort |
|--------|-------------|------|---------------|
| **I-B Direct TMDB loading** (recommended) | A custom `next/image` loader returns TMDB's own sized URLs (`https://image.tmdb.org/t/p/{w92…w1280\|original}/…`). Use `images.loader: "custom"`, or `unoptimized` for TMDB sources only. Browsers fetch from TMDB's CDN. | No server-side copy, re-encoding or self-hosting. Matches SPEC-004's stated design. No retention to manage. | Lose WebP conversion; TMDB already serves sized JPEGs. Small effort: loader file, config, tests. |
| I-C Keep the optimizer, cap it | Set `minimumCacheTTL` and a `maximumDiskCacheSize`, and clear `.next/cache/images` on each deploy | Keeps optimization | Does not resolve the "image hosting" or "derivative" concerns. On Vercel, the platform's image cache is outside app control. |

### 3.3 Termination purge (§1.D)

Write a runbook to use if TMDB access ends:
- revoke the API key;
- delete watchlist snapshot data, or drop the columns;
- clear `.next/cache/images` if I-C is kept;
- purge backups that contain snapshots.

This is documentation only; no code.

## 4. Recommendation

1. Adopt **I-B** (direct TMDB image loading). It is low effort and removes the largest uncertainty (P-4).
2. Adopt **W-A** (30-day refresh, 150-day hard expiry). Final field-level behaviour depends on TMDB's reply to the clarification request (Q1–Q3). If TMDB confirms IDs and refreshed snapshots are fine, W-A stands as proposed. If TMDB says snapshots must not be stored at all, switch to **W-B**.
3. Add the termination-purge runbook and a backup-retention rule (≤ 6 months) to the deployment-phase checklist.
4. Until the work is approved and implemented, no production launch with real users. Today's data is test-only.

## 5. Requirement and document changes this would need (on approval)

- PD-006 (product decision on caching): add the 6-month bound and the refresh rule.
- FR-007/FR-008 and SPEC-004: snapshot refresh/expiry behaviour and the next free Flyway version (expected `V7`; `V5` is taken by the admin portal, PD-022, and `V6` by the admin movie catalogue, PD-027).
- SPEC-001/SPEC-002: image loading via a TMDB loader. Record a new NFR or extend NFR-003 for "no TMDB information retained longer than 150 days".
- New TC rows for refresh, expiry, the scheduler, the image loader, and the overflow and visual regression of image components.
- Each item would be its own task (`CHORE-###`/`FR` change) cited in commits, after owner approval.

## 6. Open items

- **Measure TMDB image `Cache-Control`.** This affects P-4 only if I-C is chosen. Not measured here, to avoid making external requests without need.
- **Send the TMDB clarification request.** The draft is in `TMDB-CLARIFICATION-REQUEST-DRAFT.md`. The owner must send it from their own account; the agent has not contacted TMDB.

## 7. Owner decision

| Field | Value |
|-------|-------|
| Watchlist snapshots | ☐ W-A ☐ W-B ☐ W-C ☐ Wait for TMDB reply |
| Images | ☐ I-B ☐ I-C |
| Termination runbook + backup rule | ☐ Approve |
| Decided by / date | |

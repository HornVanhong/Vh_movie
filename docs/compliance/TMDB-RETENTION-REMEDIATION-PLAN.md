# TMDB Data Retention — Technical Remediation Plan (D-3)

> **Task:** CHORE-016 · **Open question:** OQ-FRD-011 · **Builds on:** `TMDB-DATA-RETENTION-PROPOSAL.md` (options W-A/W-B/I-B)
> **Status:** **Plan only — awaiting owner approval.** No application code, database schema or configuration has been changed.
> **Gate:** R1 (images) does not depend on TMDB's reply and can start as soon as the owner approves. R3/R4 field-level behaviour is **subject to TMDB's written answers** to the clarification request (Q1–Q6).

## 0. Summary

| Workstream | What | Depends on TMDB reply? | Effort |
|------------|------|------------------------|--------|
| R1 | Stop server-side TMDB image download, WebP conversion and self-hosting; load images directly from `image.tmdb.org` | No | Small |
| R2 | PostgreSQL audit of TMDB-derived fields (complete; see §2) | — | Done |
| R3 | Keep TMDB movie IDs as durable references | Yes (Q1) | None if confirmed |
| R4 | Watchlist snapshot 30-day refresh and 150-day cleanup | Yes (Q2, Q3); thresholds may change | Medium |
| R5 | Retention rules for backups and logs | Partly (Q5) | Docs now; config at deployment |
| R6 | Termination cleanup runbook | No | Docs |

## 1. R1 — Remove server-side image processing; use direct TMDB URLs

### Current behaviour

This was verified in a browser on 2026-12-07.
- Components pass `https://image.tmdb.org/t/p/{size}/{path}` (from `getTmdbImageUrl`) to `next/image`.
- Because `next.config.ts` allows `image.tmdb.org` in `images.remotePatterns` and no `unoptimized` or custom loader is set, the browser requests `/_next/image?url=https://image.tmdb.org/...`.
- The Next server then downloads the original, re-encodes it to WebP, stores it in `.next/cache/images` (no size cap: `maximumDiskCacheSize` is undefined in Next 15.5.29) and serves it from VH Movie's origin.
- Side effect: anyone can use VH Movie's `/_next/image` endpoint as a proxy for TMDB images.

### Target behaviour

The browser loads TMDB's own pre-sized files (`w185`, `w342`, `w500`, `w780`, `w1280`, `original`) directly from `image.tmdb.org`. VH Movie never downloads, converts, stores or serves TMDB images. `/_next/image` refuses TMDB URLs.

### Changes (on approval)

| File | Change |
|------|--------|
| `frontend/src/components/movies/TmdbImage.tsx` (**new**) | Thin wrapper around `next/image` that always sets `unoptimized` and only accepts URLs built by `getTmdbImageUrl`. It is the single place where TMDB images render. |
| `frontend/src/components/movies/MovieCard.tsx` | Poster `<Image>` → `<TmdbImage>` (w500) |
| `frontend/src/components/movies/HeroBanner.tsx` | Backdrop `<Image>` → `<TmdbImage>` |
| `frontend/src/components/movies/MovieDetailClient.tsx` | 3 usages: cast profile (w185), backdrop (w1280), poster (w500) → `<TmdbImage>` |
| `frontend/src/components/watchlist/WatchlistClient.tsx` | Poster (w342) → `<TmdbImage>` |
| `frontend/next.config.ts` | **Remove** the `image.tmdb.org` entry from `images.remotePatterns`, so `/_next/image?url=https://image.tmdb.org/...` returns 400. |
| `frontend/src/lib/tmdb-images.ts` | No functional change. Optionally a size-by-context helper, so each component asks for the smallest TMDB size that fits (performance). |
| `frontend/src/components/layout/Footer.tsx` | No change. The local TMDB logo SVG is VH Movie's own static asset, not TMDB API content. |
| Existing environments | Delete `frontend/.next/cache/images` (local builds only; nothing is deployed). |

### Tests (proposed IDs)

| TC | Level | Check |
|----|-------|-------|
| TC-058 | unit (Vitest) | `MovieCard`, `HeroBanner`, `MovieDetailClient` and `WatchlistClient` render `img.src` starting with `https://image.tmdb.org/t/p/` and never containing `/_next/image` |
| TC-059 | e2e (Playwright) | On all routes with poster fixtures: no request matches `/_next/image?url=https%3A%2F%2Fimage.tmdb.org`; image requests go to `image.tmdb.org` (intercepted and fulfilled locally) |
| TC-060 | e2e (Playwright) | `GET /_next/image?url=https://image.tmdb.org/t/p/w500/x.jpg&w=640&q=75` → `400` |

Existing TC-047 (layout and overflow) and TC-053 (poster fallbacks) must still pass.

### Risks

- Larger image payloads than WebP. Mitigation: pick the smallest TMDB size per context (`w185` cast, `w342` grid, `w500` detail, `w1280` hero). TMDB's CDN caches globally.
- The `onError` fallback must still trigger. It does today; TC-053 covers it.

## 2. R2 — PostgreSQL audit of TMDB-derived data (complete)

| Table (migration) | Column | Origin | Classification | Proposed rule |
|-------------------|--------|--------|----------------|---------------|
| `users` (V1) | all | VH Movie | Not TMDB | — |
| `refresh_tokens` (V2) | all | VH Movie | Not TMDB | — |
| `watchlist_items` (V3) | `tmdb_movie_id` BIGINT NOT NULL | TMDB identifier | **Durable reference** | Keep for as long as the user keeps the item (R3; pending Q1) |
| `watchlist_items` | `movie_title` VARCHAR(300) **NOT NULL** | TMDB content snapshot | **Retention-limited** | Refresh at 30 days; clear at 150 days (R4) |
| `watchlist_items` | `poster_path` VARCHAR(255) NULL | TMDB content snapshot | **Retention-limited** | Same |
| `watchlist_items` | `release_year` SMALLINT NULL | TMDB content snapshot | **Retention-limited** | Same |
| `watchlist_items` | `id`, `user_id`, `created_at` | VH Movie | Not TMDB | — |
| `reviews` (V4) | `tmdb_movie_id` BIGINT NOT NULL | TMDB identifier | **Durable reference** | Keep with the user's review (R3; pending Q1) |
| `reviews` | `rating`, `content`, timestamps | User-written | Not TMDB | — |
| `flyway_schema_history` | all | Tooling | Not TMDB | — |

No other table, column, file store or browser storage holds TMDB data. In-memory Caffeine caches are 2 minutes to 24 hours (compliant).

## 3. R3 — TMDB movie IDs as durable references

- **No schema change.** `tmdb_movie_id` already exists in both tables, with `> 0` checks and the unique constraints `(user_id, tmdb_movie_id)`.
- **Rule to document** in SPEC-004/SPEC-005: IDs are references to user-owned records, not cached TMDB content. Everything a user sees about a movie (title, poster, year) is either fetched live through the short-TTL backend cache or comes from a snapshot governed by R4.
- **If TMDB answers Q1 that IDs are retention-limited too:** this is a significant redesign (watchlists and reviews could not outlive 6 months). The owner would need to decide; no plan is proposed until TMDB answers.

## 4. R4 — Watchlist snapshot refresh (30 days) and cleanup (150 days)

The thresholds are configuration, not hard-coded, so they can follow TMDB's answer to Q2/Q3. 150 days leaves a 30-day safety margin under 6 months.

### Migration (proposed `V<next>__watchlist_snapshot_retention.sql`, not created)

> Renumbered 2026-12-08 (`CHORE-018`, then `CHORE-021`): use the next free Flyway version (expected `V7`; `V5` is taken by the admin portal, PD-022, and `V6` by the admin movie catalogue, PD-027). Flyway refuses a lower version added after a higher one has been applied, so do not reuse `V5`.

```sql
ALTER TABLE watchlist_items ADD COLUMN snapshot_refreshed_at TIMESTAMPTZ NULL;
UPDATE watchlist_items SET snapshot_refreshed_at = created_at;
ALTER TABLE watchlist_items ALTER COLUMN snapshot_refreshed_at SET NOT NULL;
ALTER TABLE watchlist_items ALTER COLUMN snapshot_refreshed_at SET DEFAULT NOW();
ALTER TABLE watchlist_items ALTER COLUMN movie_title DROP NOT NULL;   -- allows cleanup
CREATE INDEX idx_watchlist_snapshot_refreshed ON watchlist_items (snapshot_refreshed_at);
```

The migration is additive and reversible in practice. It is not destructive: existing titles are kept until the cleanup rule applies.

### Behaviour

1. **Add** (`WatchlistService.addToWatchlist`): unchanged, but also sets `snapshot_refreshed_at = now`.
2. **Read-time refresh** (`WatchlistService.getWatchlist`): for items on the requested page (at most 20) where `snapshot_refreshed_at < now − 30d`, call `MovieService.getMovieDetail(id)` (Caffeine-cached) and update the title, poster and year plus the timestamp. On TMDB error or timeout, keep the existing snapshot and still return the page. The refresh must never fail the request.
3. **Scheduled job** (new `WatchlistSnapshotRetentionJob`, daily at an off-peak time):
   - **(a)** Refresh the oldest stale rows in bounded batches (e.g. 200 per run, with a small delay between calls to respect TMDB rate limits).
   - **(b)** **Cleanup:** set `movie_title`, `poster_path` and `release_year` to NULL where `snapshot_refreshed_at < now − 150d`.
   - **(c)** If TMDB returns 404 (movie removed), clean up the snapshot immediately and keep the ID (owner decision Q-O3).
4. **Display after cleanup:** the API returns `movieTitle: null`. The `/watchlist` card shows "Title unavailable" and a link to `/movies/{id}`, where the live detail page loads current data.

### Affected backend files

| File | Change |
|------|--------|
| `backend/src/main/resources/db/migration/V<next>__watchlist_snapshot_retention.sql` | **New** (above; number per the note in §4) |
| `watchlist/domain/WatchlistItemEntity.java` | Add `snapshotRefreshedAt`; `movieTitle` nullable; `refreshSnapshot(...)` and `clearSnapshot()` methods |
| `watchlist/repository/WatchlistRepository.java` | Queries for stale rows (`snapshotRefreshedAt < :cutoff`, paged) and a bulk clear update |
| `watchlist/service/WatchlistService.java` | Read-time refresh (bounded, error-tolerant); inject `java.time.Clock` |
| `watchlist/service/WatchlistSnapshotRetentionJob.java` | **New.** `@Scheduled` refresh and cleanup |
| `config/` (new `SchedulingConfig` or on the application class) | `@EnableScheduling`; `Clock` bean |
| `config/` retention properties record + `application.yml` / `application-test.yml` | `app.tmdb.retention.refresh-after-days: 30`, `cleanup-after-days: 150`, `batch-size: 200`, `cron` |
| `watchlist/dto/WatchlistItemDto.java` | `movieTitle` documented as nullable |
| `docs/architecture/openapi.yaml`, `DATABASE-ERD.md` | `movieTitle` nullable; new column |

### Affected frontend files

| File | Change |
|------|--------|
| `frontend/src/types/watchlist.ts` | `movieTitle: string \| null` |
| `frontend/src/components/watchlist/WatchlistClient.tsx` | Fallback "Title unavailable" for the card text, poster link label and Remove button label |

### Tests (proposed IDs)

| TC | Level | Check |
|----|-------|-------|
| TC-061 | unit (`WatchlistServiceUnitTest`, fixed `Clock`) | 29 days → no refresh; 31 days → refresh and timestamp updated; TMDB failure → old snapshot kept, request succeeds |
| TC-062 | unit (job) | Rows older than 150 days are cleaned up (title, poster and year NULL; ID kept); rows at 149 days untouched; batch size respected |
| TC-063 | integration (Testcontainers PostgreSQL 16) | The retention migration applies on a populated database at the latest prior version: backfill equals `created_at`; `movie_title` nullable; existing rows unchanged |
| TC-064 | integration (WireMock + Testcontainers) | Job refresh against TMDB stubs: 200 updates the row; 404 cleans up the snapshot; 429/timeout leaves it unchanged |
| TC-065 | unit (Vitest) + e2e | Watchlist item with `movieTitle: null` shows "Title unavailable" with accessible names; existing TC-039 still passes |

Existing TC-034–TC-038 (ownership, duplicates, 401/404) must still pass. Requirements to amend on approval: FR-007, FR-008, SPEC-004, PD-006, and an NFR or NFR-003 extension "no TMDB-derived content retained > 150 days".

### Risks

- **Multiple backend instances** would run the job twice. Today it is a single instance; for scale-out, add a DB lock such as ShedLock (new dependency) or run the job on one instance only.
- **TMDB rate limits** during bulk refresh: mitigated by batch size, delay, and reuse of the Caffeine cache.
- **User experience** for items not viewed for over 150 days: degraded card until the detail page is opened.
- **Clock and timezone bugs:** use `Instant` and an injected `Clock` everywhere.
- **TMDB's answer may change thresholds or rule out snapshots.** If so, switch to W-B (store IDs only, resolve at read time). That has the same migration shape plus dropping columns.

## 5. R5 — Backups and logs

| Item | Current state | Rule to adopt (documented now; configured at deployment, which is not authorized yet) |
|------|---------------|-------------------------------------------------------------------------|
| Database backups | **No backup configuration exists**; nothing is deployed | Keep backups for **≤ 150 days**, matching snapshot cleanup, so no backup holds a snapshot older than 6 months. After any restore, run the retention job immediately, before serving users. Pending Q5 (does TMDB treat backups as caches?). |
| Application logs (backend) | TMDB client logs operation name and HTTP status only. No titles, overviews or image paths are logged. Default Spring console logging; no log files configured. | Keep platform log retention **≤ 6 months**. Never add TMDB content to logs (add to the code-review checklist). |
| Platform access logs (future hosting) | Will contain URL paths such as `/movies/550` (IDs only) | Retention ≤ 6 months; IDs only |
| Next.js image cache | `.next/cache/images` | **Removed by R1** |
| In-memory caches | 2 min–24 h | Compliant; no change |

## 6. R6 — Cleanup runbook if TMDB access ends (Terms §1.D)

Documentation only. To be added to the deployment runbook when deployment is authorized.

1. Disable all TMDB-dependent features (maintenance banner) and remove `TMDB_API_KEY` from every environment.
2. Clear the application caches: restart the backend (Caffeine). If R1 is not yet done, delete `.next/cache/images` on every frontend instance.
3. Database:
   - `UPDATE watchlist_items SET movie_title = NULL, poster_path = NULL, release_year = NULL;` (needs the retention migration's nullability). Before that migration, drop or blank the snapshot columns through an emergency migration.
   - Whether to delete `tmdb_movie_id` in watchlists and reviews depends on TMDB's answer to Q6. If deletion is required, delete the watchlist items and detach or delete the reviews (owner decision).
4. Purge or expire every backup that contains snapshot data, or restore-then-purge and re-back-up.
5. Remove the TMDB logo and attribution only after TMDB data is no longer displayed.
6. Record the date, the steps taken and the evidence in `TMDB-COMPLIANCE.md` §4.

## 7. Implementation order (on approval)

1. **R1** (independent; low risk; removes the largest exposure).
2. Send the TMDB letter (owner), then wait for the reply.
3. **R4** with the thresholds confirmed by TMDB (or W-B if TMDB rejects snapshots).
4. **R5/R6** into the deployment runbook when deployment is authorized.

Each step is its own task (`CHORE-###`), with requirement and SPEC updates first, and the commits cite those IDs.

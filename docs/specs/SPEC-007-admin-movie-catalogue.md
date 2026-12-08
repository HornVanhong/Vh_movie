# SPEC-007: Admin Movie Catalogue (Increment E)

> **Implements:** FR-030, FR-031, FR-032, FR-033, FR-034, FR-035, FR-036, FR-037, FR-038, FR-039, FR-040, FR-041, FR-042, FR-043, NFR-007
> **Amends (approved change requests):** FR-007, FR-008, FR-009 (OQ-FRD-022); FR-010, FR-011, FR-013, FR-022, FR-025, FR-026 (OQ-FRD-023); FR-018 (OQ-FRD-024); FR-027, FR-028 (OQ-FRD-025); NFR-006 (OQ-FRD-026); Data Requirements (OQ-FRD-027). Changes the behaviour in SPEC-004 (watchlist), SPEC-005 (reviews) and SPEC-006 (dashboard, moderation list, audit log, admin UI) as stated below; those SPECs are otherwise unchanged.
> **Decisions:** PD-027–PD-043; OQ-FRD-028–OQ-FRD-032 defaults
> **Author / role:** Claude / architect (`CHORE-021`)
> **Status:** Approved (owner, 2026-12-08, including A-1–A-6 and the recommended handling of Q-1)
> **Last Updated:** 2026-12-08

---

## 1. Summary

Administrators get a **Movies** section in `/admin` to create, search, edit, publish, archive, restore and (for never-published drafts) delete VH Movie's own catalogue entries. Entries hold metadata, an uploaded poster and backdrop (validated, re-encoded, stored in PostgreSQL) and an optional YouTube trailer key. Published entries get a public page at `/movies/custom/{id}`, a "From VH Movie" homepage section and search block, and work with watchlists and reviews. Every catalogue change writes an audit entry in the same transaction. One Flyway migration (`V6`) adds the catalogue tables, lets watchlist items and reviews point at either kind of movie, and widens the audit constraints. No video is uploaded, stored or proxied, and the backend never fetches a user-supplied URL.

---

## 2. Design

### 2.1 Identity: two kinds of movie

A movie is either a **TMDB movie** (`tmdbMovieId`, positive `long`, unchanged) or a **catalogue entry** (`catalogueMovieId`, UUID; PD-029). They never share an ID space.

- `watchlist_items` and `reviews` each get a nullable `catalogue_movie_id` FK; `tmdb_movie_id` becomes nullable. A CHECK requires **exactly one** of the two (§4).
- API DTOs that carry a movie gain `movieSource` (`TMDB | CATALOGUE`) and `catalogueMovieId`; `tmdbMovieId` becomes nullable. For TMDB rows every existing field keeps its current value, so existing TMDB clients and tests keep working.
- Frontend: a `MovieRef` union is passed to shared components instead of a bare number:
  ```ts
  type MovieRef = { source: "TMDB"; tmdbMovieId: number } | { source: "CATALOGUE"; catalogueMovieId: string };
  ```
- Public route `/movies/custom/[id]` is a static segment beside `/movies/[id]`; Next.js matches the static segment first. `/movies/custom` alone still reaches the TMDB page with id `custom`, which returns its existing `400`/not-found state.

### 2.2 Backend modules

New package `com.moviewebsite.api.catalogue`:

| Class | Responsibility |
|---|---|
| `domain/CatalogueMovieEntity` | Entry row; `@Version long version`; genres as `@ElementCollection` of `CatalogueGenre` |
| `domain/CatalogueMovieImageEntity` | Image metadata only (no bytes) |
| `domain/CatalogueMovieStatus` | `DRAFT`, `PUBLISHED`, `ARCHIVED` with the allowed-transition table (2.5) |
| `domain/CatalogueGenre` | Fixed list of 19 codes (PD-036): `ACTION, ADVENTURE, ANIMATION, COMEDY, CRIME, DOCUMENTARY, DRAMA, FAMILY, FANTASY, HISTORY, HORROR, MUSIC, MYSTERY, ROMANCE, SCIENCE_FICTION, TV_MOVIE, THRILLER, WAR, WESTERN` |
| `domain/ImageKind` | `POSTER`, `BACKDROP` |
| `repository/CatalogueMovieRepository` | Admin search, public list/search, `findByIdForUpdate` (PESSIMISTIC_WRITE), status counts |
| `repository/CatalogueMovieImageRepository` | Metadata lookups; image + owning movie status for serving |
| `repository/CatalogueImageDataRepository` | Bytes only, by image ID |
| `service/CatalogueAdminService` | FR-030–FR-036: create, list, edit, images, trailer, status, delete; writes audit entries |
| `service/CataloguePublicService` | FR-037–FR-039 and `requirePublished(id)` used by watchlist and review services |
| `service/CatalogueImageService` | FR-043 serving rules |
| `service/ImageSanitizer` | NFR-007 pipeline (2.6); no Spring or HTTP dependencies, unit-testable |
| `service/YouTubeLinkParser` | FR-034 parsing (2.7); pure function |
| `controller/AdminMovieController` | `/admin/movies/**`, class-level `@PreAuthorize("hasRole('ADMIN')")` |
| `controller/CatalogueController` | Public `/catalogue/movies/**` |
| `controller/CatalogueImageController` | `GET /catalogue/images/{imageId}` |
| `dto/*`, `error/*` | Records and exceptions in §3 |

Changed packages: `watchlist/**`, `review/**`, `audit/**`, `admin/service/AdminDashboardService`, `admin/service/ReviewModerationService`, `admin/dto/*`, `config/SecurityConfig`, `common/error/GlobalExceptionHandler`.

### 2.3 Security wiring

- `SecurityConfig`: add `.requestMatchers(HttpMethod.GET, "/api/v1/catalogue/**").permitAll()` next to the existing public `GET /movies/**`. `/api/v1/admin/**` is already `hasRole("ADMIN")` and covers `/admin/movies/**`. Every other catalogue request (review and watchlist writes) falls through to `.anyRequest().authenticated()`.
- CSRF is unchanged: every catalogue write (`POST`, `PUT`, `PATCH`, `DELETE`, including multipart uploads) needs `X-CSRF-TOKEN`. The frontend sends the header on uploads exactly as on JSON writes.
- Role and status come from the database on every request (SPEC-006 §2.1), so a suspended or demoted admin loses access to catalogue endpoints on the next request.
- **Path IDs are parsed by hand.** Catalogue path variables are bound as `String` and parsed with a shared `CatalogueIds.parse`; a malformed ID throws the same not-found exception as an unknown one. This gives FR-037 its "same `404` for drafts, archived, unknown and `abc`" property. Spring's `UUID` binding would return `400 MALFORMED_REQUEST` instead.

### 2.4 Create, edit, version check (FR-030–FR-032, PD-041, OQ-FRD-029)

1. Request DTOs trim `title` and `overview`; an `overview` that is empty after trimming becomes `null`. Bean Validation enforces lengths, runtime `1–999`, at most 5 genres, and no duplicates. Unknown genre codes fail JSON binding with `400`.
2. **Create:** status `DRAFT`, `version 0`, `createdBy = updatedBy = principal`. One `MOVIE_CREATED` entry: `before null`, `after DRAFT`, `reason` from the optional request field.
3. **Edit (`PUT`):** a full replacement of the details. In one transaction:
   1. `findByIdForUpdate` locks the row;
   2. a `request.version` that differs from `entity.version` → `409 MOVIE_VERSION_CONFLICT`;
   3. compute `changedFields` by comparing normalized values in a fixed order: `title, overview, releaseDate, runtimeMinutes, genres, trailer`;
   4. if nothing changed, return `200` with the entry unchanged: no save, no audit entry, version unchanged (OQ-FRD-029);
   5. otherwise apply the changes, save (JPA increments `version`), and record `MOVIE_UPDATED` with `changedFields`, `before = after =` the current status, and the optional reason.
4. The row lock plus the explicit version comparison serialize two concurrent saves: the second sees the bumped version and gets `409`. `@Version` stays as a backstop, and an `OptimisticLockException` also maps to `409 MOVIE_VERSION_CONFLICT`.
5. **Image changes and status changes also bump `version`**, because they touch `updated_at`/`updated_by` on the entry row. An admin with a stale form therefore reloads after any change by someone else. This is the simple reading of PD-041.

### 2.5 Status changes and delete (FR-035, FR-036, FR-042, PD-037, PD-038)

| From → To | Action | Extra rule |
|---|---|---|
| `DRAFT → PUBLISHED` | `MOVIE_PUBLISHED` | Poster required; sets `first_published_at` (once) and `published_at` |
| `PUBLISHED → ARCHIVED` | `MOVIE_ARCHIVED` | — |
| `ARCHIVED → PUBLISHED` | `MOVIE_RESTORED` | Poster required; sets `published_at` (newest-published ordering) |
| same status | — | `409 MOVIE_STATUS_UNCHANGED` |
| any other | — | `409 MOVIE_STATUS_TRANSITION_NOT_ALLOWED` |

- Check order (all inside the row lock):
  1. reason → `400`;
  2. entry exists → `404`;
  3. version → `409 MOVIE_VERSION_CONFLICT`;
  4. unchanged → `409`;
  5. transition → `409`;
  6. poster → `409 MOVIE_POSTER_REQUIRED`.
- **Delete (`DELETE /admin/movies/{id}` with a JSON body `{reason}`):** allowed only when `status = DRAFT`. The state machine never returns an entry to `DRAFT`, so `DRAFT` means "never published"; `first_published_at IS NULL` is asserted as well. Otherwise `409 MOVIE_NOT_DELETABLE`. The image rows, their bytes, and the genre rows go by `ON DELETE CASCADE`. A `MOVIE_DELETED` entry (`before DRAFT`, `after null`) is written in the same transaction. A never-published draft cannot have watchlist items or reviews (2.8), and the FKs from those tables are `ON DELETE RESTRICT` as a safety net.
- **Archiving deletes nothing.** Hiding watchlist items and reviews is done purely by query filters on `status = 'PUBLISHED'` (2.8). Republishing therefore brings everything back unchanged.

### 2.6 Image pipeline (FR-033, NFR-007, PD-033)

`PUT /admin/movies/{id}/images/{kind}` with `multipart/form-data`. The parts are:
- `file`: the image;
- `rightsConfirmed`: must be `true`;
- `credit`: optional, trimmed, at most 200 characters.

The steps run in this order, and each one fails before any later step runs:

1. **Request size.**
   - `spring.servlet.multipart.max-file-size: 5MB` (5,242,880 bytes) and `max-request-size: 6MB`.
   - `MaxUploadSizeExceededException` → `413 IMAGE_TOO_LARGE`.
   - `ImageSanitizer` checks `bytes.length <= 5_242_880` again, so the limit does not rely on container configuration.
   - Spring Security runs before multipart parsing, so anonymous and non-admin requests are refused (`401`/`403`) without the body being parsed. The CSRF token comes from the header, so the CSRF filter does not trigger parsing.
2. **Rights and credit.** `rightsConfirmed != true` → `400 RIGHTS_CONFIRMATION_REQUIRED`. A credit over 200 characters → `400 VALIDATION_ERROR`.
3. **Signature (magic bytes).** Detect the format from the first 12 bytes:
   - JPEG `FF D8 FF`;
   - PNG `89 50 4E 47 0D 0A 1A 0A`;
   - WebP `52 49 46 46 ?? ?? ?? ?? 57 45 42 50`.

   Then:
   - no match → `415 UNSUPPORTED_IMAGE_TYPE`, which covers SVG, GIF, HTML and everything else;
   - the part's declared `Content-Type` (`image/jpeg`, `image/png` or `image/webp`) differs from the detected format → `415 IMAGE_TYPE_MISMATCH`;
   - the original filename is ignored entirely.
4. **Dimensions from the header, before decoding.**
   - Open an `ImageReader` for the detected format with `setInput(stream, seekForwardOnly = true, ignoreMetadata = true)`, then call `getWidth(0)` and `getHeight(0)`, which parse only the header.
   - Width or height `< 1` or `> 4096` → `400 IMAGE_DIMENSIONS_INVALID`. No pixel data has been decoded at this point.
   - A header that can't be read → `400 IMAGE_UNREADABLE`.
5. **Decode** with the same reader.
   - Wrapped in a `Semaphore` (`app.catalogue.images.max-concurrent-decodes`, default `2`) so at most two images are decoded at once. Worst case is about 64 MiB per decode at 4096×4096 ARGB.
   - A caller waits up to 20 s for a slot, then gets `503 IMAGE_PROCESSING_BUSY`.
   - A decode failure, such as a truncated file → `400 IMAGE_UNREADABLE`.
6. **Re-encode** (A-2) to a fresh `BufferedImage` of type `TYPE_INT_RGB`.
   - Alpha is flattened onto black (`#000000`), matching the dark theme.
   - The result is written as **baseline JPEG at quality 0.85** with an `ImageWriter` given no metadata. The output therefore has no EXIF, XMP, ICC profile, comment, or thumbnail.
   - The stored content type is always `image/jpeg`, and width and height are those of the decoded image.
7. **Store** in one transaction:
   1. lock the entry;
   2. delete the existing image of the same kind (its row and bytes), which makes its URL `404`;
   3. insert the new image row with a new UUID, plus its bytes;
   4. touch the entry, which bumps the version;
   5. record `MOVIE_UPDATED` with `changedFields = poster` or `backdrop`.

   If any step fails, nothing is stored.

**Decoder library (A-1).** The JDK cannot read WebP, and fails on CMYK JPEGs, which are common from print workflows. Add TwelveMonkeys ImageIO plugins `com.twelvemonkeys.imageio:imageio-jpeg` and `imageio-webp` (BSD-3-Clause, pure Java, readers only are used). Writing uses the JDK's own JPEG writer.

**Remove an image:** `DELETE /admin/movies/{id}/images/{kind}`.
- Removing the poster of a `PUBLISHED` entry → `409 POSTER_REQUIRED_WHILE_PUBLISHED`.
- Removing a kind that has no image → `404 IMAGE_NOT_FOUND`.
- Otherwise the same delete, touch and audit as step 7.

### 2.7 Trailer link (FR-034, PD-034)

`YouTubeLinkParser.parse(String)` returns `Optional<String>` (the 11-character key), or throws a validation error. The backend never opens the URL.

- Trim the input. If it is blank, the result is "clear the trailer". If it is longer than 2048 characters → `400`.
- Parse with `java.net.URI`. The scheme must be exactly `https`, and there must be no user-info and no port other than none or `443`.
- Host matching is exact and case-insensitive. It is never a suffix or `contains` match:
  - `youtube.com`, `www.youtube.com`, `m.youtube.com`: path `/watch` with query parameter `v`, or path `/embed/{key}`;
  - `youtu.be`: path `/{key}`.
- The key must match `^[A-Za-z0-9_-]{11}$`. This is the same rule as the frontend's `isSafeYoutubeKey`.
- Anything else → `400 VALIDATION_ERROR` with field `trailerUrl`. Examples: Vimeo, `http:`, `javascript:`, `youtube.com.evil.example`, `/shorts/`, and a missing key.
- Only the key is stored. The public DTO exposes `trailerYoutubeKey`, which the frontend plays through the existing privacy-enhanced embed (`youtube-nocookie.com`).

### 2.8 Watchlist and reviews (FR-040–FR-042; amends SPEC-004 and SPEC-005)

**Watchlist**
- `POST /users/me/watchlist` accepts **exactly one** of `tmdbMovieId` or `catalogueMovieId`; both or neither → `400 VALIDATION_ERROR`.
  - The TMDB path is unchanged: it fetches the detail and stores a snapshot.
  - The catalogue path calls `CataloguePublicService.requirePublished(id)` (`404 MOVIE_NOT_FOUND` unless `PUBLISHED`), stores **no** snapshot columns, and enforces uniqueness through the partial unique index. A duplicate → `409` with the existing `WATCHLIST_ITEM_EXISTS` code.
- New paths `GET /users/me/watchlist/catalogue/{catalogueMovieId}/status` and `DELETE /users/me/watchlist/catalogue/{catalogueMovieId}`. For an entry that isn't `PUBLISHED`, both return `404` (FR-042).
- **List query:** `LEFT JOIN` the catalogue entry and its poster image, and filter `w.catalogueMovieId IS NULL OR c.status = 'PUBLISHED'`.
  - For catalogue rows, the DTO is filled from the **current** entry: `movieTitle = c.title`, `releaseYear = year(c.releaseDate)`, and `posterUrl = /api/v1/catalogue/images/{posterImageId}`.
  - The page totals count only visible rows.

**Reviews**
- New paths `GET /catalogue/movies/{id}/reviews` and `POST /catalogue/movies/{id}/reviews`, with the same request and response shapes as the TMDB paths.
  - Both call `requirePublished` first: `404` for drafts, archived, unknown, or malformed IDs. Because of this, archived entries' reviews are never listed publicly.
  - `summarizeByCatalogueMovieId` and `findPublicPageByCatalogueMovieId` mirror the existing TMDB queries, including the `visibility = VISIBLE OR author = viewer` rule (FR-025/FR-026).
- `PATCH /reviews/{id}` and `DELETE /reviews/{id}`: after the ownership check, a review of an entry that isn't `PUBLISHED` → `404 REVIEW_NOT_FOUND` (OQ-FRD-023 amendment to FR-011). The existing order stays: `404` unknown, `403` not owner, then this check, then `409 REVIEW_HIDDEN`.

**Admin moderation (FR-022 amendment)**
- `GET /admin/reviews` gains a `catalogueMovieId` filter. Sending both `tmdbMovieId` and `catalogueMovieId` → `400`.
- `AdminReviewDto` adds `movieSource`, `catalogueMovieId`, `catalogueMovieTitle` and `catalogueMovieStatus`. Reviews of archived entries **are** listed (OQ-FRD-031). Hide and restore work regardless of entry status.

**Dashboard (FR-018 amendment)**
- `AdminSummaryDto` adds `publishedMovies`, `draftMovies` and `archivedMovies`, from one `GROUP BY status` query; a missing group counts as `0`.
- `watchlistItems` keeps counting every row, including those hidden by archiving, because it reports stored data, not visible data.

### 2.9 Public catalogue reads (FR-037–FR-039, OQ-FRD-030, OQ-FRD-032)

- `GET /catalogue/movies/{id}` → `CatalogueMovieDto` for `PUBLISHED` only. Otherwise `404 MOVIE_NOT_FOUND` with the message `"Movie not found"`. The message is the same for every case and never echoes the ID.
- `GET /catalogue/movies?query&year&limit`:
  - **Without `query`** (homepage): `PUBLISHED` entries, `published_at DESC, id`, with `limit` (`1–20`, default `20`).
  - **With `query`** (search block): the query is trimmed and must be `1–100` characters, the same as FR-002. It is matched case-insensitively and literally (`LikePatterns.contains`, with `%` and `_` escaped) anywhere in the title.
  - The optional `year` (`1888–2100`, the same bounds as FR-002) filters `EXTRACT(YEAR FROM release_date) = :year`, so entries without a release date don't match (OQ-FRD-032).
  - The frontend asks for `limit=10` on search.
  - Validation errors → `400`. `year` without `query` → `400`.
- No pagination in this release (OQ-FRD-030).

### 2.10 Image serving (FR-043)

`GET /catalogue/images/{imageId}`:
- **Lookup:** fetch the image's metadata and its owning entry's status with one query. The image is shown when the status is `PUBLISHED`, or when the principal has `ROLE_ADMIN`. Otherwise, and for unknown or malformed IDs, the response is `404 IMAGE_NOT_FOUND`. The bytes are loaded only after this check.
- **Headers:**
  - `Content-Type: image/jpeg` and `Content-Length`;
  - `X-Content-Type-Options: nosniff` (already added globally by Spring Security; asserted by tests);
  - `Content-Disposition: inline`, with no filename;
  - `Content-Security-Policy: default-src 'none'; sandbox`, as defence in depth if the URL is opened directly.
- **Caching:**
  - `PUBLISHED`: `Cache-Control: public, max-age=300`. Image IDs change on replacement, so a replaced image is never served stale for longer than this; an archived entry's image may stay in a browser cache for up to 5 minutes (§5).
  - Admin view of a draft or archived entry: `Cache-Control: private, no-store`.
- **URL shape:** URLs are always relative, `/api/v1/catalogue/images/{imageId}`, so they go through the same-origin Next.js proxy. The proxy already passes binary bodies and headers through.

### 2.11 Audit (FR-027, FR-028 amendments; PD-040)

- `AuditAction` adds `MOVIE_CREATED`, `MOVIE_UPDATED`, `MOVIE_PUBLISHED`, `MOVIE_ARCHIVED`, `MOVIE_RESTORED` and `MOVIE_DELETED`. `AuditTargetType` adds `MOVIE`.
- `AdminAuditEntryEntity` adds `changedFields`, stored as a comma-separated list of field names (`VARCHAR(200)`, at most 8 known names). `AuditEntryDto.changedFields` is a `string[]`, empty for other actions.
- `AuditLogService.record(...)` gains an overload that takes `changedFields`. It still uses `Propagation.MANDATORY`, so it must run inside the caller's transaction, and the change and its entry commit or roll back together.
- The allowed names are `title, overview, releaseDate, runtimeMinutes, genres, trailer, poster, backdrop`. Field **values** are never written to the entry. The reason is an admin's free text and stays in the database only, never in logs.

### 2.12 Frontend

**Admin.** These additions sit inside `AdminShell`/`AdminGuard` and reuse `useAdminResource`, `AdminDataState` and `ReasonConfirmDialog`:

| Route | Component | Content |
|---|---|---|
| `/admin/movies` | `AdminMoviesClient` | Search box (`q`), status filter, and a table with title, status badge, release date, poster yes/no and updated time, plus pagination. "Add movie" button. Loading, empty and error-with-Retry states. |
| `/admin/movies/new` | `AdminMovieEditorClient` (create mode) | Details form; on success, routes to the edit page |
| `/admin/movies/[id]` | `AdminMovieEditorClient` (edit mode) + `AdminMovieArtworkPanel` + `AdminMovieStatusPanel` | See below |

- **Details form:**
  - Title, overview with a counter, release date (`type="date"`), runtime, and a genre checkbox group (5 maximum; further boxes disabled with an explanation).
  - YouTube trailer URL, with the rule stated as hint text.
  - Labels and errors use `aria-describedby`.
  - Server field errors are mapped onto the fields.
  - **On `409 MOVIE_VERSION_CONFLICT`:** an `role="alert"` message, "Someone else changed this movie. Reload to see the latest version.", and a Reload button. The admin's unsaved input is kept on screen until they reload.
- **Artwork panel**, one block per kind:
  - The current image (shown with `next/image` and `unoptimized`, so `/_next/image` never re-fetches it), with its credit.
  - `<input type="file" accept="image/jpeg,image/png,image/webp">`, with the rules stated **before** upload: "JPEG, PNG or WebP · up to 5 MB · up to 4096 × 4096 px".
  - A required "I confirm VH Movie has the right to use this image" checkbox and an optional credit field.
  - **Client-side pre-checks** (type and size, for fast feedback only; the backend still decides): errors are shown in an `aria-live="polite"` region and announced, and server `413`, `415` and `400` messages appear in the same place.
  - A Remove button. For a published entry's poster it is disabled, with an explanation.
- **Status panel:**
  - Buttons for the transitions valid from the current status: Publish, Archive, Restore.
  - Delete permanently, shown only for `DRAFT`.
  - Each opens `ReasonConfirmDialog`. The delete dialog has destructive wording and the confirm label "Delete permanently".
  - After a successful delete, the page routes to `/admin/movies` with a status message.
- **`AdminShell`:** adds a "Movies" nav item.
- **Dashboard:** adds three `dt`/`dd` pairs.
- **Audit log:**
  - Action and target filters gain the new values.
  - Rows show `changedFields` as "Changed: title, poster".
  - Catalogue targets link to `/admin/movies/{id}`. For a deleted entry, that page shows its not-found state.
- **Reviews moderation:** a catalogue-entry filter, and rows link to `/movies/custom/{id}` with an "Archived" badge where it applies.

**Public**

- **`/movies/custom/[id]` page** (`src/app/movies/custom/[id]/page.tsx` + `CatalogueMovieDetailClient`):
  - backdrop, poster and title;
  - an "Added by VH Movie" badge (text, not image);
  - release year, runtime and genre labels;
  - the overview as plain text;
  - credit lines under the artwork ("Poster: {credit}");
  - a trailer button that reuses `TrailerModal`, given a single YouTube video built from `trailerYoutubeKey`;
  - `WatchlistButton` and `MovieReviewsSection` with a catalogue `MovieRef`;
  - for `404`, the existing not-found UI.
- **No TMDB data on this page:** there is no TMDB rating and no cast. The global footer attribution is unchanged.
- **Home:** `HomeDiscoveryClient` renders `FromVhMovieSection` (`variant="carousel"`) above the four TMDB collections, using its own fetch, loading, error and Retry. The section is not rendered when the list is empty. A TMDB failure does not affect it, and vice versa.
- **Search:** `SearchClient` renders `FromVhMovieSection` (`variant="block"`, `limit=10`) above the TMDB results for the same `query`/`year`. It is not rendered when nothing matches, and its errors are separate from TMDB's.
- **Card:** the presentational part of `MovieCard` moves into `MovieCardView({ href, title, posterSrc, year, rating?, badge? })`. `MovieCard` (TMDB) and the catalogue cards both use it, so styling isn't duplicated (DRY).
- **Watchlist page:** `WatchlistClient` links each item by source and uses `posterUrl` for catalogue items.
- **API clients:**
  - `watchlist-api.ts` and `reviews-api.ts` take a `MovieRef`;
  - `catalogue-api.ts` (new) holds the public reads;
  - `admin-api.ts` adds the movie functions. Uploads send a `FormData` body with no explicit `Content-Type`, so the browser sets the boundary, plus the CSRF header.
- **Genre labels:** `src/lib/catalogue-genres.ts` maps the 19 codes to their display names (for example `SCIENCE_FICTION` → "Science Fiction"). A unit test checks that it has exactly the codes listed in `openapi.yaml`.
- All text is rendered through React escaping. There is no `dangerouslySetInnerHTML` anywhere on catalogue paths.

---

## 3. Interfaces

Base path `/api/v1`. Full schemas: [openapi.yaml](../architecture/openapi.yaml) 1.2.0 (tags `Admin`, `Catalogue`, `Watchlist`, `Reviews`). Admin endpoints need an active `ADMIN`. Every write needs `X-CSRF-TOKEN`. Every admin endpoint can also return `401`/`403` as in FR-016.

**Admin**

| Method & path | Request | Success | Errors |
|---|---|---|---|
| `GET /admin/movies` | `q` (≤100), `status`, `page`, `size` | `200 PagedResponse<AdminMovieListItemDto>` | `400` |
| `POST /admin/movies` | `CatalogueMovieCreateRequest` | `201 AdminMovieDto` | `400` |
| `GET /admin/movies/{id}` | — | `200 AdminMovieDto` | `404 MOVIE_NOT_FOUND` |
| `PUT /admin/movies/{id}` | `CatalogueMovieUpdateRequest` (adds `version`) | `200 AdminMovieDto` | `400`, `404`, `409 MOVIE_VERSION_CONFLICT` |
| `PUT /admin/movies/{id}/images/{kind}` | multipart `file`, `rightsConfirmed`, `credit?`; `kind` = `poster` \| `backdrop` | `200 AdminMovieDto` | `400 RIGHTS_CONFIRMATION_REQUIRED` / `IMAGE_DIMENSIONS_INVALID` / `IMAGE_UNREADABLE` / `VALIDATION_ERROR`, `404`, `413 IMAGE_TOO_LARGE`, `415 UNSUPPORTED_IMAGE_TYPE` / `IMAGE_TYPE_MISMATCH`, `503 IMAGE_PROCESSING_BUSY` |
| `DELETE /admin/movies/{id}/images/{kind}` | — | `200 AdminMovieDto` | `404 MOVIE_NOT_FOUND` / `IMAGE_NOT_FOUND`, `409 POSTER_REQUIRED_WHILE_PUBLISHED` |
| `PATCH /admin/movies/{id}/status` | `{ "status": "PUBLISHED", "reason": "Ready", "version": 3 }` | `200 AdminMovieDto` | `400`, `404`, `409 MOVIE_STATUS_UNCHANGED` / `MOVIE_STATUS_TRANSITION_NOT_ALLOWED` / `MOVIE_POSTER_REQUIRED` / `MOVIE_VERSION_CONFLICT` |
| `DELETE /admin/movies/{id}` | `{ "reason": "Duplicate draft" }` | `204` | `400`, `404`, `409 MOVIE_NOT_DELETABLE` |

**Public / user**

| Method & path | Request | Success | Errors |
|---|---|---|---|
| `GET /catalogue/movies` | `query?`, `year?` (needs `query`), `limit` (1–20, default 20) | `200 { "results": CatalogueMovieSummaryDto[] }` | `400` |
| `GET /catalogue/movies/{id}` | — | `200 CatalogueMovieDto` | `404 MOVIE_NOT_FOUND` |
| `GET /catalogue/movies/{id}/reviews` | `page`, `size` (as TMDB reviews) | `200 MovieReviewsResponseDto` | `400`, `404` |
| `POST /catalogue/movies/{id}/reviews` | `CreateReviewRequest` | `201 ReviewDto` | `400`, `401`, `403`, `404`, `409` |
| `GET /catalogue/images/{imageId}` | — | `200 image/jpeg` | `404 IMAGE_NOT_FOUND` |
| `POST /users/me/watchlist` | `{ "catalogueMovieId": "…" }` **or** `{ "tmdbMovieId": 550 }` | `201 WatchlistItemDto` | `400`, `401`, `403`, `404`, `409` |
| `GET /users/me/watchlist/catalogue/{id}/status` | — | `200 WatchlistStatusDto` | `401`, `404` |
| `DELETE /users/me/watchlist/catalogue/{id}` | — | `204` | `401`, `403`, `404` |

**Changed existing responses:**
- **`WatchlistItemDto`, `WatchlistStatusDto`, `ReviewDto`:** `tmdbMovieId` becomes nullable, and they add `movieSource` and `catalogueMovieId`. `WatchlistItemDto` also adds `posterUrl`.
- **`AdminReviewDto`** adds `movieSource`, `catalogueMovieId`, `catalogueMovieTitle` and `catalogueMovieStatus`.
- **`AdminSummaryDto`** adds 3 counts.
- **`AuditEntryDto`** adds `changedFields`.
- **`AuditAction` and `AuditTargetType`** are widened with the new values.

Examples:

```json
// CatalogueMovieCreateRequest (trailerUrl optional; reason optional, audit only)
{ "title": "Night Owl", "overview": "A projectionist…", "releaseDate": "2026-05-01",
  "runtimeMinutes": 104, "genres": ["DRAMA", "MYSTERY"],
  "trailerUrl": "https://youtu.be/dQw4w9WgXcQ", "reason": null }

// AdminMovieDto
{ "id": "3c0f…", "title": "Night Owl", "overview": "A projectionist…", "releaseDate": "2026-05-01",
  "runtimeMinutes": 104, "genres": ["DRAMA", "MYSTERY"], "trailerYoutubeKey": "dQw4w9WgXcQ",
  "status": "DRAFT", "version": 2, "firstPublishedAt": null, "publishedAt": null,
  "poster": { "url": "/api/v1/catalogue/images/a91e…", "contentType": "image/jpeg",
              "width": 1200, "height": 1800, "byteSize": 412337, "credit": "Studio X" },
  "backdrop": null, "createdAt": "2026-12-08T10:00:00Z", "updatedAt": "2026-12-08T10:04:00Z" }

// CatalogueMovieDto (public: no status, version, sizes or admin IDs)
{ "id": "3c0f…", "title": "Night Owl", "overview": "A projectionist…", "releaseDate": "2026-05-01",
  "runtimeMinutes": 104, "genres": ["DRAMA", "MYSTERY"], "trailerYoutubeKey": "dQw4w9WgXcQ",
  "posterUrl": "/api/v1/catalogue/images/a91e…", "posterCredit": "Studio X",
  "backdropUrl": null, "backdropCredit": null, "publishedAt": "2026-12-08T10:06:00Z" }

// CatalogueMovieSummaryDto
{ "id": "3c0f…", "title": "Night Owl", "releaseDate": "2026-05-01", "posterUrl": "/api/v1/catalogue/images/a91e…" }

// WatchlistItemDto (catalogue)
{ "id": "77aa…", "movieSource": "CATALOGUE", "tmdbMovieId": null, "catalogueMovieId": "3c0f…",
  "movieTitle": "Night Owl", "posterPath": null, "posterUrl": "/api/v1/catalogue/images/a91e…",
  "releaseYear": 2026, "createdAt": "2026-12-08T11:00:00Z" }

// AuditEntryDto (MOVIE_UPDATED)
{ "id": "9a2d…", "actorId": "e41c…", "action": "MOVIE_UPDATED", "targetType": "MOVIE",
  "targetId": "3c0f…", "reason": null, "beforeState": "DRAFT", "afterState": "DRAFT",
  "changedFields": ["title", "runtimeMinutes"], "createdAt": "2026-12-08T10:04:00Z" }
```

---

## 4. Data Changes

Flyway `V6__admin_movie_catalogue.sql` (PD-027). Existing rows are untouched, apart from relaxed `NOT NULL`s. Full definitions are in [DATABASE-ERD.md](../architecture/DATABASE-ERD.md).

```sql
CREATE TABLE catalogue_movies (
    id                  UUID          PRIMARY KEY,
    title               VARCHAR(300)  NOT NULL,
    overview            VARCHAR(2000) NULL,
    release_date        DATE          NULL,
    runtime_minutes     SMALLINT      NULL,
    trailer_youtube_key VARCHAR(11)   NULL,
    status              VARCHAR(20)   NOT NULL DEFAULT 'DRAFT',
    first_published_at  TIMESTAMPTZ   NULL,
    published_at        TIMESTAMPTZ   NULL,
    version             BIGINT        NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by_user_id  UUID          NULL REFERENCES users (id) ON DELETE SET NULL,
    updated_by_user_id  UUID          NULL REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_catalogue_title CHECK (char_length(btrim(title)) BETWEEN 1 AND 300),
    CONSTRAINT chk_catalogue_runtime CHECK (runtime_minutes IS NULL OR runtime_minutes BETWEEN 1 AND 999),
    CONSTRAINT chk_catalogue_trailer CHECK (trailer_youtube_key IS NULL OR trailer_youtube_key ~ '^[A-Za-z0-9_-]{11}$'),
    CONSTRAINT chk_catalogue_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
    CONSTRAINT chk_catalogue_published_at CHECK (status <> 'PUBLISHED' OR published_at IS NOT NULL),
    CONSTRAINT chk_catalogue_first_published CHECK ((status = 'DRAFT') = (first_published_at IS NULL))
);
CREATE INDEX idx_catalogue_status_updated   ON catalogue_movies (status, updated_at DESC);
CREATE INDEX idx_catalogue_published        ON catalogue_movies (published_at DESC) WHERE status = 'PUBLISHED';

CREATE TABLE catalogue_movie_genres (
    movie_id UUID        NOT NULL REFERENCES catalogue_movies (id) ON DELETE CASCADE,
    genre    VARCHAR(30) NOT NULL,
    PRIMARY KEY (movie_id, genre),
    CONSTRAINT chk_catalogue_genre CHECK (genre IN ('ACTION','ADVENTURE','ANIMATION','COMEDY','CRIME',
        'DOCUMENTARY','DRAMA','FAMILY','FANTASY','HISTORY','HORROR','MUSIC','MYSTERY','ROMANCE',
        'SCIENCE_FICTION','TV_MOVIE','THRILLER','WAR','WESTERN'))
);

CREATE TABLE catalogue_movie_images (
    id                 UUID         PRIMARY KEY,
    movie_id           UUID         NOT NULL REFERENCES catalogue_movies (id) ON DELETE CASCADE,
    kind               VARCHAR(10)  NOT NULL,
    content_type       VARCHAR(20)  NOT NULL,
    width              INTEGER      NOT NULL,
    height             INTEGER      NOT NULL,
    byte_size          INTEGER      NOT NULL,
    rights_confirmed   BOOLEAN      NOT NULL,
    credit             VARCHAR(200) NULL,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by_user_id UUID         NULL REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT uq_catalogue_image_kind UNIQUE (movie_id, kind),
    CONSTRAINT chk_catalogue_image_kind CHECK (kind IN ('POSTER', 'BACKDROP')),
    CONSTRAINT chk_catalogue_image_type CHECK (content_type = 'image/jpeg'),
    CONSTRAINT chk_catalogue_image_dims CHECK (width BETWEEN 1 AND 4096 AND height BETWEEN 1 AND 4096),
    CONSTRAINT chk_catalogue_image_size CHECK (byte_size > 0),
    CONSTRAINT chk_catalogue_image_rights CHECK (rights_confirmed)
);

CREATE TABLE catalogue_image_data (
    image_id UUID  PRIMARY KEY REFERENCES catalogue_movie_images (id) ON DELETE CASCADE,
    bytes    BYTEA NOT NULL
);

-- Watchlist: exactly one movie reference; catalogue rows carry no TMDB snapshot
ALTER TABLE watchlist_items
    ALTER COLUMN tmdb_movie_id DROP NOT NULL,
    ALTER COLUMN movie_title   DROP NOT NULL,
    ADD COLUMN catalogue_movie_id UUID NULL REFERENCES catalogue_movies (id) ON DELETE RESTRICT,
    ADD CONSTRAINT chk_watchlist_one_movie CHECK ((tmdb_movie_id IS NULL) <> (catalogue_movie_id IS NULL)),
    ADD CONSTRAINT chk_watchlist_snapshot CHECK (
        (tmdb_movie_id IS NOT NULL AND movie_title IS NOT NULL)
        OR (catalogue_movie_id IS NOT NULL AND movie_title IS NULL AND poster_path IS NULL AND release_year IS NULL));
CREATE UNIQUE INDEX uq_watchlist_user_catalogue ON watchlist_items (user_id, catalogue_movie_id)
    WHERE catalogue_movie_id IS NOT NULL;

-- Reviews: exactly one movie reference
ALTER TABLE reviews
    ALTER COLUMN tmdb_movie_id DROP NOT NULL,
    ADD COLUMN catalogue_movie_id UUID NULL REFERENCES catalogue_movies (id) ON DELETE RESTRICT,
    ADD CONSTRAINT chk_reviews_one_movie CHECK ((tmdb_movie_id IS NULL) <> (catalogue_movie_id IS NULL));
CREATE UNIQUE INDEX uq_reviews_user_catalogue ON reviews (user_id, catalogue_movie_id)
    WHERE catalogue_movie_id IS NOT NULL;
CREATE INDEX idx_reviews_catalogue_updated ON reviews (catalogue_movie_id, updated_at DESC)
    WHERE catalogue_movie_id IS NOT NULL;

-- Audit: widen allowlists, relax reason for catalogue create/edit, add changed_fields
ALTER TABLE admin_audit_log DROP CONSTRAINT chk_audit_action;
ALTER TABLE admin_audit_log DROP CONSTRAINT chk_audit_target_type;
ALTER TABLE admin_audit_log DROP CONSTRAINT chk_audit_reason;
ALTER TABLE admin_audit_log
    ADD COLUMN changed_fields VARCHAR(200) NULL,
    ADD CONSTRAINT chk_audit_action CHECK (action IN
        ('ADMIN_BOOTSTRAPPED', 'USER_SUSPENDED', 'USER_REACTIVATED', 'REVIEW_HIDDEN', 'REVIEW_RESTORED',
         'MOVIE_CREATED', 'MOVIE_UPDATED', 'MOVIE_PUBLISHED', 'MOVIE_ARCHIVED', 'MOVIE_RESTORED', 'MOVIE_DELETED')),
    ADD CONSTRAINT chk_audit_target_type CHECK (target_type IN ('USER', 'REVIEW', 'MOVIE')),
    ADD CONSTRAINT chk_audit_reason CHECK (reason IS NOT NULL
        OR action IN ('ADMIN_BOOTSTRAPPED', 'MOVIE_CREATED', 'MOVIE_UPDATED')),
    ADD CONSTRAINT chk_audit_changed_fields CHECK ((action = 'MOVIE_UPDATED') = (changed_fields IS NOT NULL));
```

- **Existing constraints still hold.** `uq_watchlist_user_movie` and `uq_reviews_user_movie` keep working because PostgreSQL treats `NULL`s as distinct, so they constrain TMDB rows only. `chk_watchlist_tmdb_id` and `chk_reviews_tmdb_id` (`> 0`) pass for `NULL`.
- **Image bytes live in their own table**, so no JPA query can load them by accident. Only `CatalogueImageDataRepository.findBytes(imageId)` reads them (§7).
- **`ON DELETE RESTRICT` from watchlist and reviews to catalogue entries** is a safety net. Deleting is only allowed for drafts, which can't have such rows (2.5).
- **Retention migration:** the TMDB retention migration moves to the next free version, expected `V7` (PD-027; `docs/compliance/` already updated).
- **Hibernate `ddl-auto=validate`:** the new entities must match exactly. The `catalogue_movie_genres` element collection maps to `@CollectionTable` with `@Enumerated(STRING)`.

---

## 5. Edge Cases & Error Handling

| Case | Expected behaviour |
|------|--------------------|
| Malformed ID (`abc`) on any catalogue path | Same `404` as an unknown ID (2.3); never `400 MALFORMED_REQUEST` |
| Visitor requests a draft, archived, unknown or malformed entry | Identical `404 MOVIE_NOT_FOUND` bodies apart from `path` |
| Two admins save the same entry | Row lock + version: the first wins, the second gets `409 MOVIE_VERSION_CONFLICT`; no audit entry for the second |
| Admin saves without changes | `200`, same version, no audit entry (OQ-FRD-029) |
| Admin uploads a poster while another edits details | Upload bumps the version, so the details save gets `409`; the admin reloads and re-applies |
| Publish without poster | `409 MOVIE_POSTER_REQUIRED`; stays `DRAFT` |
| Remove poster on `ARCHIVED` entry | Allowed; restore later needs a new poster |
| `DRAFT → ARCHIVED`, `PUBLISHED → DRAFT`, any `→ DRAFT` | `409 MOVIE_STATUS_TRANSITION_NOT_ALLOWED` |
| Delete a `PUBLISHED` or `ARCHIVED` entry | `409 MOVIE_NOT_DELETABLE` |
| Upload exactly 5,242,880 bytes | Accepted, provided it passes the other checks. The test fixture is a valid JPEG padded after its end marker |
| Upload 5,242,881 bytes | `413 IMAGE_TOO_LARGE`; nothing stored |
| SVG / GIF / HTML / PDF | `415 UNSUPPORTED_IMAGE_TYPE` |
| PNG bytes declared `image/jpeg` | `415 IMAGE_TYPE_MISMATCH` |
| PNG header declaring 4097×100 with garbage pixel data | `400 IMAGE_DIMENSIONS_INVALID`. Not `IMAGE_UNREADABLE`, which proves the header check runs before decoding |
| Header declaring 0×0 | `400 IMAGE_DIMENSIONS_INVALID` |
| Truncated JPEG | `400 IMAGE_UNREADABLE` |
| CMYK JPEG, WebP, PNG with alpha | Accepted; stored as RGB JPEG (alpha flattened onto black) |
| JPEG with EXIF GPS, XMP, comment, ICC | Served copy has none of them |
| Upload without `rightsConfirmed=true` | `400 RIGHTS_CONFIRMATION_REQUIRED` |
| More than 2 concurrent uploads | Extra callers wait for a slot (up to 20 s), then `503 IMAGE_PROCESSING_BUSY` |
| Image replaced | Old image ID returns `404`; new ID served |
| Archived entry's image in a browser cache | May show for up to 5 minutes from cache (`max-age=300`); the server returns `404` at once |
| Trailer `https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=10` | Accepted; key `dQw4w9WgXcQ` (other query params ignored) |
| Trailer `https://youtube.com.evil.example/watch?v=…`, `https://evil.example/youtube.com/watch?v=…`, `http://youtu.be/…`, `javascript:…`, Vimeo, `/shorts/…` | `400 VALIDATION_ERROR` (field `trailerUrl`) |
| Overview containing `<script>` | Stored as text; rendered escaped |
| Watchlist `POST` with both IDs or neither | `400 VALIDATION_ERROR` |
| User saved/reviewed entry, then it is archived | Hidden from watchlist and public reviews; `POST` review / add returns `404`; author `PATCH`/`DELETE` returns `404`; rows kept; all return on republish |
| Archived entry's review in the admin moderation list | Listed with `catalogueMovieStatus: ARCHIVED`; hide/restore allowed |
| Search `year` with an entry without a release date | Not matched (OQ-FRD-032) |
| `GET /catalogue/movies?year=2024` without `query` | `400 VALIDATION_ERROR` |
| Audit insert fails during any catalogue write | Whole transaction rolls back; `500 INTERNAL_ERROR`; no partial image or status change |
| Deleted entry's audit entries | Kept; the link to `/admin/movies/{id}` shows the editor's not-found state |

---

## 6. Acceptance Criteria → Test Cases

Backend tests live under `backend/src/test/java/com/moviewebsite/api/` (new `catalogue/`, plus the existing `admin/`, `audit/`, `watchlist/`, `review/` and `common/`). Image fixtures are **generated inside the tests** (ImageIO plus hand-built byte arrays for headers, EXIF segments and truncation), so no binary files are committed. Frontend tests are under `frontend/tests/`.

| Criterion (Given / When / Then) | TC ID | Type |
|---|---|---|
| FR-016, FR-030–FR-036: every `/admin/movies/**` endpoint → `401` anonymous, `403` `USER`; writes without CSRF → `403`, nothing changes | TC-104 | integration |
| FR-030, FR-027: create → `201 DRAFT`, one `MOVIE_CREATED` (reason optional); public page `404` | TC-105 | integration |
| FR-030: blank / 301-char title, runtime `0`/`1000`, six genres, unknown or duplicate genre → `400`, nothing saved, no audit | TC-106 | integration |
| FR-031: `q` case-insensitive and literal (`%`), `status` filter, newest updated first, `size=51` / `q` > 100 → `400` | TC-107 | integration |
| FR-032, FR-027: edit → new values, `MOVIE_UPDATED` lists exactly the changed fields; no-op edit → no entry, same version (OQ-FRD-029) | TC-108 | integration |
| FR-032, PD-041: outdated version → `409`, other admin's change kept; unknown → `404`; invalid → `400` | TC-109 | integration |
| FR-033, FR-027: JPEG with GPS EXIF uploaded as poster → `200`, served copy has no metadata; replace → old URL `404`; audit names `poster` | TC-110 | integration |
| FR-033: no rights confirmation → `400`; credit > 200 → `400`; remove poster of `PUBLISHED` → `409`; remove backdrop → `200` | TC-111 | integration |
| NFR-007: 5,242,881 bytes → `413`; SVG, GIF, HTML-as-PNG → `415`; PNG-as-JPEG → `415`; 4097×100 header → `400`; 4096×4096 → accepted; 5,242,880 bytes → accepted; truncated → `400`; nothing stored after errors | TC-112 | integration |
| NFR-007: `ImageSanitizer` checks signature then header dimensions before decoding (garbage-pixel 4097 PNG gives `DIMENSIONS`, not `UNREADABLE`); output is RGB JPEG with no EXIF/XMP/ICC/comment; WebP, CMYK and alpha inputs handled; decode limit enforced | TC-113 | unit |
| FR-034: parser accepts the three URL forms and `www.`/`m.` hosts; rejects Vimeo, `http`, `javascript:`, look-alike hosts, user-info, ports, `/shorts/`, bad keys; API stores only the key, empty value clears, audit names `trailer` | TC-114 | unit + integration |
| FR-035, FR-027: publish (poster required), archive, restore with reasons → correct public visibility and one entry each with before/after and reason; unchanged / `DRAFT→ARCHIVED` / outdated version → `409`; blank reason → `400` | TC-115 | integration |
| FR-036, FR-027: delete never-published draft → `204`, entry/images/bytes gone, `MOVIE_DELETED` kept; `PUBLISHED`/`ARCHIVED` → `409`; no reason → `400`; unknown → `404` | TC-116 | integration |
| FR-037: published entry → `CatalogueMovieDto` (no admin fields); draft, archived, unknown and `abc` → identical `404` bodies apart from `path` | TC-117 | integration |
| FR-038, FR-039: list → only `PUBLISHED`, newest published first, `limit` ≤ 20; search literal and case-insensitive, `limit=10`, `year` filter excludes undated entries; `year` without `query` → `400` | TC-118 | integration |
| FR-040, FR-007–FR-009: add published entry → `201` with current title and poster URL; again → `409`; draft → `404`; both or neither ID → `400`; status and remove endpoints; existing TMDB watchlist tests unchanged | TC-119 | integration |
| FR-041, FR-010, FR-013, FR-025, FR-026: catalogue review submit, summary (`4.0`/`1`), hidden excluded for others, author sees own hidden, second review → `409`, draft → `404` | TC-120 | integration |
| FR-042, FR-008, FR-011, FR-013, FR-022: archive hides watchlist item and reviews, add/review → `404`, author edit/delete → `404`, rows still exist; republish restores them; admin moderation list still shows them as `ARCHIVED` | TC-121 | integration |
| FR-043, NFR-007: published image → `200` with `image/jpeg`, `nosniff`, `inline`, CSP and cache headers; draft image → `404` for visitor and `USER`, `200` for admin (`no-store`); unknown/malformed → `404` | TC-122 | integration |
| FR-018: summary adds `publishedMovies: 2`, `draftMovies: 1`, `archivedMovies: 1`; empty DB → `0` | TC-123 | integration |
| FR-027, FR-028: new actions/target filterable; `changedFields` names only (no field values in any column); audit failure rolls back create, upload and status change | TC-124 | integration |
| FR-022: `catalogueMovieId` filter, both filters → `400`, DTO carries source, title, status | TC-125 | integration |
| FR-007, FR-010, FR-027, Data Requirements: `V6` applies on populated `V5` data; TMDB rows intact; invalid inserts (both/neither movie IDs, catalogue row with snapshot, `MOVIE_PUBLISHED` without reason, `MOVIE_UPDATED` without `changed_fields`, `USER_SUSPENDED` without reason, bad genre/status/key) rejected; `ddl-auto=validate` passes | TC-126 | integration |
| NFR-007: no outbound fetch of user URLs. A source scan of `catalogue/**` finds no `RestClient`, `WebClient`, `HttpClient`, `URL.openStream`/`openConnection` or `ImageIO.read(URL)` | TC-127 | unit |
| FR-031, NFR-006: admin movies list (filters sent, badges, empty, Retry) | TC-128 | unit |
| FR-030, FR-032, FR-034, NFR-006: editor form (labels, field errors, genre limit, trailer hint, `409` conflict message + Reload keeps input) | TC-129 | unit |
| FR-033, NFR-006, NFR-007: artwork panel (rules stated before upload, `accept`, rights checkbox required, client pre-check messages and server `413`/`415`/`400` announced in live region, poster remove disabled when published) | TC-130 | unit |
| FR-035, FR-036, NFR-006: status panel (only valid buttons, reason dialog for each, delete only for draft, delete routes back with status message) | TC-131 | unit |
| FR-037: public detail page (badge "Added by VH Movie", credits, trailer button, overview escaped, no TMDB rating/cast, not-found state) | TC-132 | unit |
| FR-038, FR-039: "From VH Movie" section on home and search (shown/hidden, error + Retry independent of TMDB) | TC-133 | unit |
| FR-040, FR-041, FR-008: `WatchlistButton`, `WatchlistClient`, `MovieReviewsSection` with catalogue `MovieRef` (correct endpoints, links to `/movies/custom/{id}`, poster URL) | TC-134 | unit |
| FR-018, FR-022, FR-028: dashboard counts, audit `changedFields` and new filters, moderation catalogue link and Archived badge | TC-135 | unit |
| FR-030, FR-033, FR-035, FR-037–FR-039: admin journey by keyboard: create → upload poster → publish → seen on home, search and detail page → archive → detail `404` | TC-136 | e2e |
| NFR-006: `/admin/movies`, `/admin/movies/new`, `/admin/movies/[id]`, `/movies/custom/[id]` at 375/768/1280 without page-level horizontal scroll; every Tab stop visibly focused | TC-137 | e2e |
| FR-040, FR-041, FR-016: signed-in user saves and reviews a catalogue entry and sees it in `/watchlist`; `USER` opening `/admin/movies` sees "Access denied" with no admin request | TC-138 | e2e |
| NFR-006, NFR-007: owner checklist: keyboard + screen reader on the movie editor and upload control; real upload through `docker compose`; `exiftool` on the served image shows no metadata | TC-139 | manual |

Full steps and expected results: `docs/tests/TEST-PLAN.md`.

**Re-verification of amended requirements:** the existing TCs of FR-007–FR-011, FR-013, FR-018, FR-022, FR-025–FR-028 and NFR-006 are re-run unchanged as regression tests, together with the new TCs mapped above.

---

## 7. Security / Performance Notes

- **Authorization:** URL rule + `@PreAuthorize` + stored role (SPEC-006). Watchlist and review writes for catalogue entries derive the user from the principal only. A browser-supplied `catalogueMovieId` is only a reference and is checked with `requirePublished`.
- **No SSRF:** the backend has no code path that fetches a URL taken from input. Trailer URLs are parsed, never requested (TC-127). Images are only accepted as uploaded bytes (PD-032).
- **No XSS through artwork:**
  - SVG and HTML are refused by signature.
  - Everything stored is a server-encoded JPEG.
  - Responses carry `nosniff`, `inline`, and a `sandbox` CSP.
  - Images are served from the site's own origin, so no third-party host sees visitors' requests.
- **No XSS through text:** catalogue text is plain text in JSON, and React escapes it. The trailer embed is built only from a validated 11-character key.
- **Decompression bombs:** the header dimension cap (4096×4096) is checked before any pixel buffer exists, and the decode semaphore limits concurrent memory use to about 2 × 64 MiB. The JVM heap needs headroom for this; the backend container's memory setting is recorded in the verify report.
- **Storage:** images live in PostgreSQL (PD-032), so they are included in database backups and survive Railway redeploys. Expected volume is small (a poster at 1200×1800 is about 0.3–0.6 MB as JPEG q0.85). The database size is checked in the verify report.
- **Logging:**
  - Never log image bytes, credit lines, reasons, overviews or trailer URLs. Log the entry ID and error code only.
  - `ImageSanitizer` exceptions carry codes, not file contents.
- **Rate limiting:** none on admin endpoints (A-5 in SPEC-006). Public catalogue reads are plain indexed queries.
- **TMDB:** nothing new is fetched or stored. Catalogue pages show no TMDB data and are labelled "Added by VH Movie" (PD-043). Footer attribution is unchanged.

---

## 8. Files Expected to Change

Backend:
- `backend/pom.xml` (TwelveMonkeys `imageio-jpeg`, `imageio-webp`)
- `backend/src/main/resources/db/migration/V6__admin_movie_catalogue.sql` (new)
- `backend/src/main/resources/application.yml`, `backend/src/main/resources/application-test.yml` (multipart limits, `app.catalogue.images.*`)
- `backend/src/main/java/com/moviewebsite/api/catalogue/**` (new)
- `backend/src/main/java/com/moviewebsite/api/audit/**` (`AuditAction`, `AuditTargetType`, entity, DTO, `AuditLogService`, repository filter)
- `backend/src/main/java/com/moviewebsite/api/watchlist/**`
- `backend/src/main/java/com/moviewebsite/api/review/**`
- `backend/src/main/java/com/moviewebsite/api/admin/service/AdminDashboardService.java`, `admin/service/ReviewModerationService.java`, `admin/controller/AdminReviewController.java`, `admin/dto/**`
- `backend/src/main/java/com/moviewebsite/api/config/SecurityConfig.java`
- `backend/src/main/java/com/moviewebsite/api/common/error/GlobalExceptionHandler.java`
- `backend/src/test/java/com/moviewebsite/api/catalogue/**` (new)
- `backend/src/test/java/com/moviewebsite/api/admin/AdminAccessIT.java`, `admin/AdminDashboardIT.java`, `admin/ReviewModerationIT.java`
- `backend/src/test/java/com/moviewebsite/api/audit/AdminAuditLogIT.java`, `audit/AuditAtomicityIT.java`
- `backend/src/test/java/com/moviewebsite/api/watchlist/**`, `review/**`, `common/FlywayMigrationIT.java`, `support/**`

Frontend:
- `frontend/src/app/(admin)/admin/movies/**` (new)
- `frontend/src/app/movies/custom/[id]/page.tsx` (new)
- `frontend/src/components/admin/**` (new `AdminMovies*` components; `AdminShell`, `AdminDashboardClient`, `AdminAuditLogClient`, `AdminReviewsClient`)
- `frontend/src/components/catalogue/**` (new: `CatalogueMovieDetailClient`, `FromVhMovieSection`)
- `frontend/src/components/movies/MovieCard.tsx` (+ `MovieCardView`), `HomeDiscoveryClient.tsx`, `SearchClient.tsx`, `TrailerModal.tsx` (accept a single key, if needed)
- `frontend/src/components/watchlist/WatchlistButton.tsx`, `WatchlistClient.tsx`
- `frontend/src/components/reviews/MovieReviewsSection.tsx`
- `frontend/src/lib/catalogue-api.ts`, `catalogue-genres.ts` (new); `admin-api.ts`, `watchlist-api.ts`, `reviews-api.ts`
- `frontend/src/types/catalogue.ts` (new); `admin.ts`, `watchlist.ts`, `review.ts`
- `frontend/tests/components/AdminMovies*.test.tsx`, `CatalogueMovieDetail.test.tsx`, `FromVhMovieSection.test.tsx`, `CatalogueGenres.test.ts` (new); `WatchlistFlow.test.tsx`, `MovieReviewsSection.test.tsx`, `AdminDashboardClient.test.tsx`, `AdminAuditLogClient.test.tsx`, `AdminReviewsClient.test.tsx`, `MovieCard.test.tsx`
- `frontend/tests/e2e/admin-movies.spec.ts`, `catalogue.spec.ts` (new); `admin-mocks.ts`, `admin-responsive-a11y.spec.ts`

Docs: `docs/architecture/openapi.yaml`, `docs/architecture/DATABASE-ERD.md`, `docs/tests/TEST-PLAN.md`, `docs/traceability.md`, `README.md`/`SETUP.md` (admin movie section, if behaviour is described there).

---

## 9. Open Questions

Product questions are all resolved (PD-027–PD-043, OQ-FRD-028–OQ-FRD-032). The owner approved A-1–A-6 on 2026-12-08, and for Q-1 the recommendation: implement to 5 MB now and choose (a) or (b) in the deployment SPEC.

- **A-1: New dependency.** TwelveMonkeys ImageIO `imageio-jpeg` and `imageio-webp` (BSD-3-Clause) to read WebP and CMYK JPEG. Without it, WebP uploads cannot be accepted as PD-033 requires.
- **A-2: Stored format is always JPEG** (quality 0.85, RGB, alpha flattened onto black). This keeps stored size bounded and strips all metadata in one step. The trade-off is that transparent PNG/WebP artwork loses its transparency.
- **A-3: Images and status changes bump the entry version** (2.4), so any change by another admin makes a stale form save fail with `409`.
- **A-4: Public image caching** is `max-age=300`, so an archived entry's image can stay in a visitor's browser cache for up to 5 minutes. The server itself stops serving it immediately.
- **A-5: Bad catalogue IDs return `404`, not `400`,** on every catalogue path (2.3), for FR-037's indistinguishable `404`.
- **A-6: Concurrent image decodes are capped at 2** (configurable). Extra uploads wait up to 20 s, then get `503 IMAGE_PROCESSING_BUSY`.
- **Q-1: Vercel request-size risk (needs a decision before production, not before implementation).**
  - Uploads and image responses pass through the Next.js `/api/v1/*` route handler (PD-014).
  - On Vercel, Function request and response bodies are limited to **4.5 MB**. Uploads between 4.5 and 5 MB would be refused by Vercel before reaching the backend, which falls short of NFR-007's 5 MB limit.
  - Large re-encoded backdrops may also exceed 4.5 MB.
  - Local Docker and a VPS are not affected.
  - Options:
    - **(a)** Raise a change request to lower the upload limit to 4 MB and cap the stored JPEG size.
    - **(b)** Route only `/api/v1/admin/movies/*/images/*` and `/api/v1/catalogue/images/*` through a Vercel rewrite instead of the function. Whether rewrites to an external origin avoid the limit must be checked against Vercel's current documentation first.
    - **(c)** Accept the limitation until deployment.
  - Recommendation: implement to the approved 5 MB now, and decide (a) or (b) in the deployment SPEC.

## 10. Implementation Notes (CHORE-022, CHORE-023, 2026-12-08)

Clarifications made while implementing the backend. None changes approved behaviour; they are listed so the owner can review them.

| # | Topic | What the SPEC says | What was implemented, and why |
|---|-------|--------------------|-------------------------------|
| N-1 | Names | `CataloguePublicService.requirePublished`; duplicate save → "the existing `WATCHLIST_ITEM_EXISTS` code" | The service is `CatalogueService`. The code that already exists is `WATCHLIST_ALREADY_EXISTS`, and that is what is returned (the SPEC's intent is to reuse the existing code). |
| N-2 | Unknown `{kind}` | Only `poster` and `backdrop` exist; not specified otherwise | `PUT`/`DELETE /admin/movies/{id}/images/{other}` → generic `404 NOT_FOUND` |
| N-3 | Truncated images | Decode failure → `400 IMAGE_UNREADABLE` | The image decoders silently accept some truncated files (grey fill, no exception). A structural completeness check runs before decoding: JPEG must contain an end-of-image marker after its scan data, PNG must reach its `IEND` chunk, and WebP must be as long as its RIFF header says. Failing any of these gives `IMAGE_UNREADABLE`. |
| N-4 | Header dimensions | `ImageReader.getWidth(0)/getHeight(0)` | Same for JPEG and WebP. For PNG the `IHDR` width and height are read directly, because the JDK PNG reader refuses out-of-range sizes such as `0×0` with a generic error before they can be classified. Still no pixel data is decoded before the check. |
| N-5 | Upload check order | 1 size → 2 rights/credit → 3 signature … | Implemented in that order. The entry is checked to exist (`404 MOVIE_NOT_FOUND`) after rights and credit and before the signature check. Decoding runs outside the database transaction. |
| N-6 | Malformed upload request | Not specified | A missing `file` part, or a non-multipart body sent to the upload endpoint → `400 MALFORMED_REQUEST`. This was previously a `500` for any endpoint. |
| N-7 | Test file paths | `catalogue/ImageSanitizerTest.java`, `catalogue/YouTubeLinkParserTest.java` | `catalogue/service/…`, because the tests use package-private constructors. TEST-PLAN paths have been updated. |
| N-8 | Not-found UI on `/movies/custom/[id]` | "the existing not-found UI" | The not-found block inside `MovieDetailClient` moved into a shared `MovieNotFound` component, used by both detail pages. A non-UUID id shows it without calling the API. The edit page `/admin/movies/[id]` has its own "Movie not found" state for unknown, malformed and deleted entries. |
| N-9 | `409 MOVIE_VERSION_CONFLICT` on a status change | Alert + Reload specified for the details form | The status panel does the same: the reason dialog closes and the same alert with Reload appears. Other `409`s (`MOVIE_POSTER_REQUIRED`, `MOVIE_STATUS_UNCHANGED`, …) stay inside the dialog. Reload fetches the entry first and then resets the form, so the form never shows stale values. The details form always saves with the latest `version` from the page, because image changes bump it (A-3). |
| N-10 | Moderation catalogue filter | "a catalogue-entry filter" | A separate "VH Movie entry ID (optional)" input next to the TMDB movie ID. The client checks the UUID format and rejects both filters together. The backend still returns `400` for both. |
| N-11 | Component props | `WatchlistButton` / `MovieReviewsSection` with a `MovieRef` | The `movieId: number` prop became `movie: MovieRef` (`{ source: "TMDB", id }` or `{ source: "CATALOGUE", id }`). Effects depend on `source` and `id`, not on the object, so a new object for the same movie does not refetch. |
| N-12 | `unoptimized` images | Artwork panel | Also used for catalogue cards, the detail page and catalogue watchlist posters, so `/_next/image` never re-fetches a backend-served image. `next.config.ts` is unchanged: the images are same-origin paths. |
| N-13 | Status message after delete | "routes to `/admin/movies` with a status message" | Done through `?notice=deleted`; the list shows a `role="status"` message. |
| N-14 | TC-134 file path | `WatchlistFlow.test.tsx`, `MovieReviewsSection.test.tsx` | Catalogue cases are in `CatalogueWatchlistReviews.test.tsx`; the existing two files only moved to the `movie` prop. The TEST-PLAN path is updated. |

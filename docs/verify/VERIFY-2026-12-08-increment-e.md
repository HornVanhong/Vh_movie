# Verification Report — Increment E: Admin Movie Catalogue (CHORE-022, CHORE-023)

> **Date:** 2026-12-08
> **Requirement IDs:** FR-030–FR-043, NFR-007; amended FR-007–FR-011, FR-013, FR-016, FR-018, FR-022, FR-025–FR-028, NFR-006
> **SPEC:** SPEC-007
> **Verifier:** Claude (developer + tester roles)
> **Result:** Automated scope passes (TC-104–TC-138). **TC-139 (owner manual checklist) is not run**, so no requirement is marked `Verified`.

## Scope

Branch `chore-021-admin-movie-catalogue`.

| Part | Commits | Content |
|---|---|---|
| Backend (CHORE-022) | `c84f731`, `91f307d`, `e06cb37`, `5f8388e`, `12a607e` | See `VERIFY-2026-12-08-increment-e-backend.md` |
| Frontend (CHORE-023) | `2d37a11` | `/admin/movies`, `/admin/movies/new`, `/admin/movies/[id]` (details form, artwork panel, status panel), `/movies/custom/[id]`, "From VH Movie" home carousel and search block, `MovieCardView`, `MovieRef` watchlist and reviews, dashboard counts, audit `MOVIE_*` + "Changed:", moderation catalogue filter, admin nav "Movies" |
| Frontend tests | `87e40d1`, `55b3d73` | Vitest TC-128–TC-135; Playwright TC-136–TC-138; e2e catalogue API mock |

Product boundary: still artwork and YouTube trailer **keys** only. There is no video upload, playback proxy or URL fetching. The trailer plays through the existing `youtube-nocookie.com` embed, built from a validated 11-character key. No catalogue path uses `dangerouslySetInnerHTML` (repository grep: none in `frontend/src`).

## Environment

- macOS, Node v24.16.0, Next.js 15.5.29, Chromium (Playwright).
- Backend results: see the backend report (JDK 21, Testcontainers PostgreSQL 16).
- A `next dev` server not started by this task was running on `:3000` from `frontend/`. Playwright therefore ran against a production build of an isolated copy of `frontend/` served on `:3100` (`PLAYWRIGHT_BASE_URL=http://127.0.0.1:3100`); see LESSONS_LEARNED 2026-12-08 (dev server and `next build` share `.next/`).

## Commands executed and actual results

| Command | Result |
|---------|--------|
| `npm run typecheck` | Pass |
| `npm run lint` | `✔ No ESLint warnings or errors` |
| `npm run build` | Compiled successfully; new routes `/admin/movies`, `/admin/movies/new`, `/admin/movies/[id]`, `/movies/custom/[id]` |
| `npm run test` (Vitest) | 30 files, **101 tests passed** (before: 22 files, 60 tests) |
| `PLAYWRIGHT_BASE_URL=http://127.0.0.1:3100 npx playwright test` | **25 passed** (before: 21) |
| `./backend/mvnw -f backend/pom.xml verify` (CHORE-022) | 79 unit + 60 integration tests pass |
| `python3 -m unittest discover -s .claude/hooks -p "test_*.py"` | OK |
| `python3 .claude/hooks/trace_check.py` | `[guard:trace_check] OK` |

## Test cases

TC-104–TC-127 (backend): Pass, evidence in `VERIFY-2026-12-08-increment-e-backend.md`.

| TC ID | Result | Evidence / notes |
|-------|--------|-----------------|
| TC-128 | Pass | `AdminMoviesClient.test.tsx`: captioned table and column headers, status badges, poster Yes/No, edit links; `q`/`status`/`page` sent; empty state; error Retry refetches; delete notice |
| TC-129 | Pass | `AdminMovieEditor.test.tsx`: hints and errors through `aria-describedby`, focus on the first invalid field, create body and redirect, sixth genre disabled with the explanation, server field error on `trailerUrl`, `409` alert keeps typed input and Reload shows the server copy, not-found state |
| TC-130 | Pass | `AdminMovieArtworkPanel.test.tsx`: rules text before upload and linked to the input, `accept` list, 6 MB and GIF pre-checks and server `413`/`415`/`400` in the `aria-live` region, Upload disabled until rights confirmed, multipart body with `rightsConfirmed`/credit/CSRF and **no** explicit `Content-Type`, published poster Remove disabled with explanation |
| TC-131 | Pass | `AdminMovieStatusPanel.test.tsx`: Publish+Delete / Archive / Restore only; reason required; Escape returns focus; status body `{status, reason, version}`; other `409`s stay in the dialog; a version conflict shows the Reload alert; delete wording, "Delete permanently", `DELETE` body `{reason}`, route to `/admin/movies?notice=deleted` |
| TC-132 | Pass | `CatalogueMovieDetail.test.tsx`: badge, credits, genre labels, runtime, `<script>` overview shown as text, no TMDB rating/cast, trailer modal uses `youtube-nocookie.com/embed/{key}`, minimal entry, `404` and malformed-id not-found (no API call) |
| TC-133 | Pass | `FromVhMovieSection.test.tsx`: home section above "Trending This Week", links to `/movies/custom/{id}`, hidden when empty, own Retry while TMDB renders and vice versa; search sends `query`, `year`, `limit=10`, block above TMDB results, independent errors |
| TC-134 | Pass | `CatalogueWatchlistReviews.test.tsx`: catalogue status/add/remove endpoints, mixed watchlist links and posters, review POST to `/catalogue/movies/{id}/reviews`; `CatalogueGenres.test.ts`: label map equals the 19 codes parsed from `openapi.yaml` |
| TC-135 | Pass | `AdminDashboardClient.test.tsx` (12 counts), `AdminAuditLogClient.test.tsx` ("Changed: title, poster", target link to `/admin/movies/{id}`, new actions and `MOVIE` filter sent), `AdminReviewsClient.test.tsx` (catalogue link, Archived badge, filter sent, both filters rejected) |
| TC-136 | Pass | `e2e/admin-movies.spec.ts`: keyboard only, from Movies → Add movie → form → upload (file chooser opened with Space) with rights → publish with reason → home, search, detail + trailer → archive → detail shows not-found; audit log shows "Movie archived" and "Changed: poster" |
| TC-137 | Pass | `e2e/admin-responsive-a11y.spec.ts`: 4 routes × 375/768/1280 with no page-level horizontal scroll (long title); list table scrolls inside its region at 375px; every Tab stop on the 4 routes shows an outline or ring |
| TC-138 | Pass | `e2e/catalogue.spec.ts`: `USER` adds to watchlist (`aria-pressed`), submits a 4-star review, `/watchlist` links to `/movies/custom/{id}`, `/admin/movies` shows "Access denied" with no `/api/v1/admin/*` request |
| TC-139 | **Not run** | Owner manual checklist, below |

Regression: existing tests were adjusted only where the new code changed a contract or added a request:
- the `movie` prop on `WatchlistButton` and `MovieReviewsSection`;
- twelve dashboard counts;
- `SearchClient.test.tsx` and `home-discovery.spec.ts` now answer the new catalogue request, so their TMDB error/Retry checks stay unambiguous.

## Owner manual checks (TC-139)

Run on the real stack (`docker compose up`), per TEST-PLAN §4 "Admin movie catalogue":

1. The 4 movie routes at 375 / 768 / 1280px have no page-level horizontal scroll.
2. Form, genre boxes, file picker, rights box, credit, Remove and status buttons work by keyboard with visible focus.
3. A screen reader announces the upload rules before a file is chosen, and announces errors for a GIF and for a file over 5 MB.
4. Publish, archive, restore and delete each ask for a reason; Escape returns focus.
5. Upload a real phone photo with GPS data, download the served image, and run `exiftool`: no EXIF, GPS, XMP or ICC data.
6. A published entry shows "Added by VH Movie", credits and trailer; drafts and archived entries are unreachable for visitors.
7. A user's saved and reviewed entry disappears from their watchlist after archiving and returns after republishing.
8. (From the backend report) Upload a file over 5 MB through the real server: the servlet container's multipart limit answers `413 IMAGE_TOO_LARGE`.

## Implementation notes for owner review

Recorded in SPEC-007 §10:
- **N-8:** shared `MovieNotFound`.
- **N-9:** a version conflict on a status change shows the same alert and Reload as the form; Reload loads first, then resets the form.
- **N-10:** the moderation catalogue filter is a separate UUID input; both filters are rejected on the client too.
- **N-11:** the `movie: MovieRef` prop.
- **N-12:** catalogue images use `unoptimized` everywhere.
- **N-13:** `?notice=deleted`.
- **N-14:** TC-134 path.

## Known limitations

- Q-1 (Vercel 4.5 MB request body limit) is unchanged and is decided in the deployment SPEC.
- The `:3000` dev server that was already running served `500` for the new routes during this session, because `npm run build` in `frontend/` rewrote the shared `.next/` directory. It needs a restart (stop it, then `npm run dev`); the source code is not affected.

## Decision

Increment E passes all automated checks (TC-104–TC-138). FR-030–FR-043, NFR-007 and the amended requirements stay `Approved` until the owner runs TC-139 and signs off.

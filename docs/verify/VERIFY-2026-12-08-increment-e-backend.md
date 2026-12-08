# Verification Report — Increment E backend (CHORE-022)

> **Date:** 2026-12-08
> **Requirement IDs:** FR-030–FR-043, NFR-007; amended FR-007–FR-011, FR-013, FR-018, FR-022, FR-025–FR-028 (backend parts)
> **SPEC:** SPEC-007
> **Verifier:** Claude (developer + tester roles, `CHORE-022`)
> **Result:** Pass (backend scope). Requirement statuses unchanged until the frontend (`CHORE-023`) completes Increment E.

## Scope

Backend of SPEC-007 on branch `chore-021-admin-movie-catalogue`, delivered in four commits:

| Increment | Commit | Content |
|---|---|---|
| 1 | `c84f731` | Flyway `V6`, catalogue entities and repositories, nullable watchlist/review movie IDs, audit `changedFields`, TwelveMonkeys readers (A-1) |
| 2 | `91f307d` | `ImageSanitizer` (NFR-007 pipeline), `YouTubeLinkParser` (FR-034), no-outbound-fetch scan |
| 3–4 | `e06cb37` | `/admin/movies/**`, upload flow, public `/catalogue/movies`, image serving, error mappings, multipart config |
| 5 | `5f8388e` | Catalogue watchlist and reviews, archive visibility (FR-042), moderation filter and fields, dashboard counts |

Out of scope: frontend (`CHORE-023`, TC-128–TC-138) and owner manual checks (TC-139).

Product boundary: only still artwork (JPEG/PNG/WebP, stored as re-encoded JPEG) and YouTube trailer **keys** are accepted. No video upload, streaming or URL fetching exists in the code; TC-127 scans the catalogue sources for outbound HTTP/URL APIs.

## Environment

- macOS, Docker Desktop 29.2.0, Testcontainers PostgreSQL `16-alpine`, WireMock for TMDB.
- JDK 21 (`JAVA_HOME=$(/usr/libexec/java_home -v 21)`).

## Commands executed and actual results

| Command | Result |
|---------|--------|
| `./backend/mvnw -f backend/pom.xml verify` | BUILD SUCCESS: 79 unit tests and 60 integration tests, 0 failures (before: 37 + 37) |
| `python3 .claude/hooks/trace_check.py` | `[guard:trace_check] OK` |
| `python3 -m unittest discover -s .claude/hooks -p "test_*.py"` | OK |
| Log scan of a catalogue test run, searching for test titles, overviews, credits, reasons, trailer keys/URLs and EXIF markers | No matches. The only `ERROR` lines are the 5 deliberate audit-failure tests, which log the path and exception class only |

## Test cases

| TC ID | Result | Evidence / notes |
|-------|--------|-----------------|
| TC-104 | Pass | `admin/AdminAccessIT`: 2 reads and 6 writes, run anonymously (writes with a valid CSRF token → `401`), as `USER` (`403`, no data), and as admin without or with a wrong `X-CSRF-TOKEN` (`403`). Entry, image and audit unchanged |
| TC-105 | Pass | `catalogue/AdminMovieCrudIT`: `version 0` (see L-1), one `MOVIE_CREATED`, reason or null, public `404` |
| TC-106 | Pass | `catalogue/AdminMovieCrudIT`: also overview 2001 and reason 501 |
| TC-107 | Pass | `catalogue/AdminMovieCrudIT`: `%` matched literally |
| TC-108 | Pass | `catalogue/AdminMovieCrudIT`: `changed_fields = title,runtimeMinutes`; no field values in audit columns; a no-op edit writes nothing |
| TC-109 | Pass | `catalogue/AdminMovieCrudIT`: missing `version` → `400` |
| TC-110 | Pass | `catalogue/AdminMovieImageIT`: served JPEG has no APP1/APP2/APP13/COM segments and no GPS/XMP/comment text |
| TC-111 | Pass | `catalogue/AdminMovieImageIT`: also an unknown kind (`404`) and an unknown entry (`404 MOVIE_NOT_FOUND`) |
| TC-112 | Pass | `catalogue/AdminMovieImageIT`: 5,242,880 bytes accepted and 5,242,881 rejected; 4096×4096 PNG accepted; nothing stored on any rejection |
| TC-113 | Pass | `catalogue/service/ImageSanitizerTest` (8): a garbage PNG declaring 4097 px → `DIMENSIONS_INVALID`, and the check holds no decode permit; WebP lossy/lossless, CMYK JPEG, alpha flattened, truncated JPEG/PNG/WebP |
| TC-114 | Pass | `catalogue/service/YouTubeLinkParserTest` (33 cases) + `AdminMovieCrudIT` (stored key only, cleared by empty value, audit `trailer`) |
| TC-115 | Pass | `catalogue/AdminMovieStatusIT` |
| TC-116 | Pass | `catalogue/AdminMovieStatusIT`: genre, image and bytes rows cascade-deleted; `MOVIE_DELETED` remains |
| TC-117 | Pass | `catalogue/CataloguePublicIT`: the four `404` bodies are identical apart from `path`/`timestamp` |
| TC-118 | Pass | `catalogue/CataloguePublicIT`: also `limit=0`, year 1800, 101-character query |
| TC-119 | Pass | `watchlist/CatalogueWatchlistIT`: snapshot columns stay null; the list follows renames and poster replacement |
| TC-120 | Pass | `review/CatalogueReviewIT` |
| TC-121 | Pass | `catalogue/CatalogueArchiveIT`: review rows byte-identical after archive and republish; a non-owner still gets `403` |
| TC-122 | Pass | `catalogue/CatalogueImageServingIT`: path traversal refused by the request firewall (`400`) |
| TC-123 | Pass | `admin/AdminDashboardIT` |
| TC-124 | Pass | `audit/AdminAuditLogIT` (filters, `changedFields`, no catalogue text in any column) + `audit/AuditAtomicityIT` (create, upload, publish rolled back) |
| TC-125 | Pass | `admin/ReviewModerationIT`: also hide on an archived entry's review |
| TC-126 | Pass | `common/FlywayMigrationIT` |
| TC-127 | Pass | `catalogue/NoOutboundFetchTest` |

Existing suites (`WatchlistControllerIT`, `ReviewControllerIT`, unit tests, Increment D ITs) still pass after the DTO changes (`tmdbMovieId` nullable, `movieSource`, `catalogueMovieId`).

## Implementation notes for owner review

Recorded in SPEC-007 §10 (N-1–N-7). Most relevant:
- **N-1:** the duplicate-save code is the existing `WATCHLIST_ALREADY_EXISTS`; the SPEC text said `WATCHLIST_ITEM_EXISTS`.
- **N-3:** structural completeness checks reject truncated files that the decoders would otherwise silently fill with grey (L-2).
- **N-6:** a missing file part or a non-multipart upload is now `400 MALFORMED_REQUEST`; before, this returned `500` on any endpoint.

## Known limitations

- Q-1 (Vercel 4.5 MB function body limit) is unchanged and is decided in the deployment SPEC.
- MockMvc bypasses the servlet container's multipart limit, so `413` for > 5 MB is proven through the sanitizer's own check. The container limit (`spring.servlet.multipart.max-file-size: 5MB`) is configured but only exercised by a live server; it is added to the TC-139 manual list.

## Decision

Backend of Increment E passes. Requirement statuses stay `Approved` until CHORE-023 (frontend, TC-128–TC-138) and the owner checks (TC-139) are done.

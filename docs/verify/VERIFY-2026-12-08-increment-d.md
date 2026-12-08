# Verification Report — Increment D: Admin Portal, Review Moderation, Audit Log, Help Page

> **Date:** 2026-12-08
> **Requirement IDs:** FR-016–FR-029, NFR-006; amended FR-005, FR-011, FR-013, FR-014, NFR-002
> **SPEC:** SPEC-006
> **Verifier:** Claude (developer + tester roles, `CHORE-019` backend, `CHORE-020` frontend)
> **Result:** **Pass.** All automated test cases (TC-066–TC-102) pass, and the owner passed the manual TC-103 checklist on 2026-12-08. NFR-006 is `Verified`.

## Scope

All of SPEC-006 on branch `chore-018-admin-portal-requirements`:

- **Backend** (`CHORE-019`): detailed in [VERIFY-2026-12-08-increment-d-backend.md](VERIFY-2026-12-08-increment-d-backend.md) (TC-066–TC-091, commits `58af6c1`…`8eb737e`).
- **Frontend** (`CHORE-020`, this report):
  - `/admin` route group (`AdminGuard`, `AdminShell`, overview, users, reviews, audit log), `ReasonConfirmDialog`, shared `AdminDataState` and `useAdminResource`.
  - `admin-api.ts` and `types/admin.ts`.
  - Navbar Admin link (desktop and mobile).
  - Footer Help link.
  - `MovieReviewsSection` changes: "Hidden by moderator" badge and help text, Edit removed on hidden reviews, `409 REVIEW_HIDDEN` handling.
  - Static `/help` page.

## Environment

- macOS, Node v24.16.0, Next.js 15 production build (`next start`), Playwright 1.65.2 Chromium, Vitest + jsdom.
- Backend: JDK 21, Docker Desktop 29.2.0, Testcontainers PostgreSQL 16, WireMock (see backend report).
- Frontend E2E tests mock `/api/v1` with `page.route`, as the existing suites do. The real API contract is covered by the backend integration tests, against the same DTO shapes as `openapi.yaml` 1.1.0.

## Commands executed and actual results

| Command | Result |
|---------|--------|
| `cd frontend && npm run typecheck` | Pass (no errors) |
| `npm run lint` | `✔ No ESLint warnings or errors` |
| `npm run build` | Compiled successfully; new routes `/admin`, `/admin/users`, `/admin/reviews`, `/admin/audit-log`, `/help` |
| `npm run test` (Vitest) | **22 files, 60/60 tests pass** (was 36; +24) |
| `npm run test:e2e` (Playwright) | **22/22 pass** (17 existing + 5 new), 1.2 min |
| `./backend/mvnw -f backend/pom.xml verify` | BUILD SUCCESS: 37 unit + 37 integration tests (backend report; no backend code changed since) |
| `python3 .claude/hooks/trace_check.py` | `[guard:trace_check] OK` |

## Test cases (frontend)

| TC ID | Result | Evidence / notes |
|-------|--------|-----------------|
| TC-092 | Pass | `tests/components/AdminGuard.test.tsx`: skeleton, sign-in link `/login?next=%2Fadmin` (URL-encoded, same as the existing review sign-in link), "Access denied" with zero `/admin` requests, children for ADMIN |
| TC-093 | Pass | `AdminDashboardClient.test.tsx`: nine `dt`/`dd` pairs and `generatedAt`; Retry refetches |
| TC-094 | Pass | `AdminUsersClient.test.tsx`: `q`/`status`/`role` sent; empty state; no action on own or admin rows; row updates; `409` shown inside the dialog |
| TC-095 | Pass | `ReasonConfirmDialog.test.tsx`: focus on textarea; Tab/Shift+Tab and focus guards stay inside; blank/whitespace/501 disabled, 1/500 enabled; counter + error in `aria-describedby`; Escape returns focus |
| TC-096 | Pass | `AdminReviewsClient.test.tsx`: movie link, HTML in content rendered as text, filter sent, hide and restore update badges, empty and Retry states, local movie-ID validation |
| TC-097 | Pass | `AdminAuditLogClient.test.tsx`: "System" actor, before → after, reason; filters sent; no write controls; empty and Retry states |
| TC-098 | Pass | `MovieReviewsSection.test.tsx`: badge + "Only you can see this review.", no Edit, Delete kept, headline uses `reviewCount`; `409 REVIEW_HIDDEN` during an open edit leaves edit mode with a clear message |
| TC-099 | Pass | `HelpPage.test.tsx` (five `h2` sections, attribution notice, zero form controls) + `Footer.test.tsx` (Help → `/help`) |
| TC-100 | Pass | `tests/e2e/admin.spec.ts`: whole flow by keyboard only. Each control is reached by pressing Tab; Enter activates it |
| TC-101 | Pass | `tests/e2e/admin-responsive-a11y.spec.ts`: 4 admin pages at 375/768/1280 and `/help` signed out; **owner sweep: every width 768–1023px on `/`, `/admin`, `/admin/users` signed in as ADMIN with the Admin link visible**, plus every 15px with quick search focused; also asserts the primary nav does not run under the right-hand cluster; every Tab stop on the admin pages and `/help` has an outline or ring |
| TC-102 | Pass | `tests/e2e/admin.spec.ts`: signed-out sign-in screen; USER "Access denied" with no `/api/v1/admin/*` request; Admin link absent for USER (desktop + mobile), present for ADMIN |
| TC-103 | Pass | Owner manual checklist passed 2026-12-08 (TEST-PLAN §4; boxes below) |

Backend TC-066–TC-091: all Pass (backend report).

## Defects found and fixed during verification

1. **Admin navbar squeezed at 768px (found by the owner-requested TC-101 sweep).** The Admin link made the signed-in header 44px wider. The page did not scroll sideways. Instead the shrinkable left block (logo + primary nav, 299px of content) was squeezed, so the nav links ran 8px under the search box, or 40px with search focused. A plain `scrollWidth` check alone would not catch this. Fix: for admins only, the account link shows just its icon below `lg`. The display name stays its accessible name and tooltip. Regular users' header is unchanged. The sweep now also asserts no overlap.
2. **Footer 2.4px overflow at 768px**, caused by the new Help link pushing the TMDB logo past the edge on every page. Fix: the footer link row wraps, and the attribution text is capped at `md`. Existing NFR-004 E2E (TC-047) still passes.
3. **`/admin/users` overflowed 186px at 375px.** A visually hidden (`sr-only`, absolutely positioned) table header escaped the table's `overflow-x-auto` region, because the region was not a positioned ancestor. Fix: `relative` on both table scroll regions. Recorded in LESSONS_LEARNED.
4. TEST-PLAN TC-079 path corrected to `admin/AdminAccessIT.java`, where the test lives.

## Implementation notes and deviations

- **Account name collapses to an icon for admins below `lg`** (fix 1). Approved by the owner on 2026-12-08 and recorded in SPEC-006 §2.11 and §9 (A-6).
- `ReasonConfirmDialog` has its own copy of the focus-trap and focus-guard logic used by `TrailerModal`, rather than a shared helper, because `TrailerModal.tsx` is not in SPEC-006 §8. It is a candidate for a later DRY chore.
- New helper files are not listed in SPEC-006 §8:
  - `src/components/admin/useAdminResource.ts` and `format.ts` (inside the listed `components/admin/**`);
  - test helpers `tests/support/admin-fixtures.tsx` and `tests/e2e/admin-mocks.ts`.
- On a mid-session `401`/`403` from an admin call, the view calls `refreshUser()`, so `AdminGuard` re-evaluates (SPEC §2.11). This is covered by code review, not by a dedicated test.
- The frontend validates the movie ID and UUID filters before calling the API, so a bad filter shows a field error instead of a Retry error.

## Requirement status

| Requirement | Status | Evidence |
|---|---|---|
| FR-005, FR-011, FR-013, FR-014, NFR-002 (amended) | **Verified** | All linked TCs Pass, incl. TC-078, TC-079, TC-084, TC-086, TC-098 |
| FR-016–FR-029 | **Verified** | All linked TCs Pass (TC-066–TC-102) |
| NFR-006 | **Verified** | TC-092–TC-102 Pass; TC-103 passed by the owner (2026-12-08) |
| NFR-004 | **Verified** | Owner manual sign-off 2026-12-08, incl. the updated 768px navbar and footer |

FRD status lines and `docs/traceability.md` are updated, and there is an FRD change-log row. No requirement text was changed. At the owner's request, the inline notes on FR-005, FR-011, FR-013, FR-014 and NFR-002 now read "re-verified under SPEC-006 on 2026-12-08".

## Owner sign-off (completed 2026-12-08)

### 1. TC-103 / NFR-006: admin keyboard and accessibility checklist (TEST-PLAN §4, "Admin portal and help page")

Run against the real stack:

1. `docker compose up`, then register an account.
2. Set `ADMIN_BOOTSTRAP_EMAIL` to that account's email and restart the backend (SETUP.md, "First administrator").
3. Register a second user and write a review with it.

Then check at 375px, 768px and 1280px+:

- [x] `/admin`, `/admin/users`, `/admin/reviews`, `/admin/audit-log` and `/help` have no page-level horizontal scroll.
- [x] Admin nav, filters, tables, pagination and every action button work by keyboard with visible focus.
- [x] The reason dialog traps focus, announces its title, requires a reason, and Escape returns focus to the trigger.
- [x] Loading, empty and error-with-Retry states are clear on every admin view (stop the backend to see the error state).
- [x] **Screen reader spot check** (VoiceOver: Cmd+F5): table captions, column headers and status/visibility badges are announced.
- [x] Signed-out and `USER` visitors see no admin data; the navbar Admin link appears only for admins.
- [x] A review author sees "Hidden by moderator" on their hidden review and never the moderation reason.
- [x] Confirm the admin-only navbar change at 768–1023px: the account link shows only its icon (approved, A-6).

### 2. NFR-004: existing manual acceptance (passed 2026-12-08)

- Sign off `VERIFY-2026-12-07-nfr004-manual-acceptance.md` (core routes × 375/768/1280, keyboard, focus, forms, TMDB attribution).
- Increment D changed the shared header and footer (Admin link, Help link, wrapping footer links), so please look at the navbar and footer again at 768px on a couple of core pages while signing off. The automated NFR-004 suite (TC-047, all routes in both auth states, 768–1023px sweep) still passes.

## Decision

Increment D is complete. All automated and manual checks pass. FR-005, FR-011, FR-013, FR-014, FR-016–FR-029 and NFR-002 were promoted to `Verified` on evidence, and NFR-004 and NFR-006 after the owner's sign-off on 2026-12-08. The owner approved merging `chore-018-admin-portal-requirements` into `main`.

# Verification Report — NFR-004 Manual Acceptance Checklist (Section 4)

> **Date:** 2026-12-07 (revision 2, after owner-authorized `BUG-001`–`BUG-007`)
> **Requirement IDs:** NFR-004 (TC-006, TC-007, TC-011, TC-013, TC-047–TC-053)
> **SPEC:** SPEC-001, SPEC-002, SPEC-003, SPEC-004, SPEC-005
> **Tasks:** CHORE-011 (checklist), BUG-001–BUG-007 (fixes)
> **Verifier:** AI verifier (agent pre-check); owner manual review completed 2026-12-08.
> **Result:** **Pass. `NFR-004` is `Verified`** (owner sign-off 2026-12-08, §13). All 7 findings from revision 1 (F-1–F-7) are fixed and covered by regression tests.

> **Increment D note (`CHORE-020`, 2026-12-08):** SPEC-006 changed the shared header and footer: a navbar Admin link for admins (icon-only, with the account link collapsed to its icon at 768–1023px, SPEC-006 A-6) and a footer Help link with a wrapping link row. Agent re-check: Vitest 60/60, Playwright 22/22 (TC-047 overflow 0 on all 8 routes in both auth states; new TC-101 sweeps 768–1023px as `ADMIN`). The owner re-checked the 768px navbar and footer as part of this sign-off.

> **Revision 2a note (`CHORE-012`, owner decision D-1):** after revision 2, the footer notice changed to the TMDB API Terms §3 wording: "This website uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB." Agent re-check: Vitest 35/35, Playwright 17/17 (TC-047 overflow on all 8 routes in both auth states still 0), typecheck, lint and build pass. Footer captures at 375/768/1280 (overflow 0) are in `docs/verify/evidence/TMDB-COMPLIANCE/footer-d1-*.png`. The 48 route screenshots in §5 were taken before this text change and still show the previous wording. Owner §9 T1 should be checked against the new wording.

> **Rename note (`CHORE-017`):** the site is now called **VH Movie** (formerly CineVault). Evidence and screenshots in this report were captured under the old name, and references to the "CineVault" brand mark mean the site's header brand mark. Re-check: Vitest 36/36 and Playwright 17/17 pass, including TC-047 (no 768px header overflow with the new name) and TC-052 (TMDB logo smaller than the brand mark). The owner's manual checks should use the new name.

## 1. Purpose and rules

This document is the Section 4 manual acceptance checklist from `docs/tests/TEST-PLAN.md`, organised across all 8 routes, for the owner to review.

- **Agent result** columns hold what the AI verifier measured in a real Chromium browser with keyboard input. The evidence is in `docs/verify/evidence/NFR-004/`.
- **Owner result** columns are blank on purpose. Only the owner fills them in. The agent has not recorded any manual result on the owner's behalf.
- `NFR-004` may be promoted to `Verified` only after the owner completes §3–§8 and signs §12.
- Revision 1 (commit `41473a0`) evidence is kept unchanged in `docs/verify/evidence/NFR-004/before-fixes/` for before/after comparison.

## 2. Changes since revision 1 (owner-authorized fixes)

| Bug | Finding | Change | Files |
|-----|---------|--------|-------|
| BUG-001 | F-1: signed-in navbar 33px overflow at 768px | Tighter `md` spacing. Quick search is `w-36` (focus `w-44`) below `lg`, with the original `w-52`/`w-64` at `lg+`. Display name truncates at 80px below `lg`. Auth buttons use `whitespace-nowrap`/`shrink-0`. No redesign; layout at `lg+` is unchanged. | `frontend/src/components/layout/Navbar.tsx` |
| BUG-002 | F-2: trailer dialog did not trap focus | Tab/Shift+Tab now cycle inside the dialog. Two focus guards catch Tab leaving the cross-origin YouTube iframe, whose key events never reach the page, and return focus to the dialog. Escape and focus-return behaviour are kept. | `frontend/src/components/movies/TrailerModal.tsx` |
| BUG-003 | F-3: login/register errors not linked or announced | New shared `FieldError` component plus `fieldErrorProps` (`aria-invalid` + `aria-describedby`) and `useFocusFirstInvalid`. After a failed submit, focus moves to the first invalid field in visual order. This also covers server-side `fieldErrors` on register. Validation rules are unchanged. | `frontend/src/components/auth/FieldError.tsx` (new), `LoginClient.tsx`, `RegisterClient.tsx` |
| BUG-004 | F-4: star picker had 5 Tab stops and no arrow keys | WAI-ARIA radio-group pattern: roving `tabIndex` (one stop, on the checked star or star 1). Arrow keys move and select with wrapping, and Home/End go to the ends. Mouse/hover behaviour is unchanged. | `frontend/src/components/reviews/StarRatingInput.tsx` |
| BUG-005 | F-5: Escape did not close the mobile menu | Escape closes the menu and returns focus to the toggle. Toggle icons are now `aria-hidden`. | `frontend/src/components/layout/Navbar.tsx` |
| BUG-006 | F-6: TMDB mark was a text badge | Replaced with TMDB's official **"Alt short (blue)"** SVG, unmodified. Its SHA-256 `8e7b30f7…95f6c` equals the content hash in TMDB's published filename. Rendered at 12px tall, smaller than the CineVault mark, with alt text "TMDB (The Movie Database) logo", beside the existing non-endorsement notice. This matches SPEC-001 ("TMDB SVG logo asset complying with TMDB brand guidelines"). The notice text is unchanged (see §10 for owner decisions). | `frontend/public/attribution/tmdb-logo-alt-short-blue.svg` (new), `frontend/src/components/layout/Footer.tsx` |
| BUG-007 | F-7: card names read "No Poster 8.1 …" | New shared `PosterPlaceholder`. It is decorative inside named links and `role="img"` "No poster available for {title}" when standalone (detail page). Movie-card links are named "{Title}, {Year}, TMDB rating {N} out of 10". The watchlist poster link is named "{Title} poster". | `frontend/src/components/movies/PosterPlaceholder.tsx` (new), `MovieCard.tsx`, `MovieDetailClient.tsx`, `WatchlistClient.tsx` |

No backend, API contract, auth, watchlist or review logic was changed.

## 3. Environment and method

| Item | Value |
|------|-------|
| Code under test | Working tree for this commit (frontend rebuilt with `npm run build`) |
| Server | `npm run start -- -H 127.0.0.1 -p 3000` (Next.js 15 production build) |
| Browser | Playwright Chromium |
| API | `/api/v1/**` intercepted in the browser with synthetic fixtures (same approach as `frontend/tests/e2e/*`). TMDB image and YouTube iframe requests were blocked, so posters show the fallback and the trailer iframe is empty. |
| Auth states | **Every route was run both signed out and signed in.** Signed out: `/watchlist` and `/account` redirect to `/login?next=…`. Signed in: `/login` and `/register` redirect to `/account`. The audit records the final URL. |
| Viewports | `375×812`, `768×1024`, `1280×800` |
| Script | `docs/verify/evidence/NFR-004/agent-precheck-audit.cjs` (run: `node docs/verify/evidence/NFR-004/agent-precheck-audit.cjs docs/verify/evidence/NFR-004` with the server running) |
| Raw results | `docs/verify/evidence/NFR-004/results.json`: 48 records (8 routes × 3 viewports × 2 auth states) + 2 redirect checks |
| Screenshots | `docs/verify/evidence/NFR-004/<route>-<viewport>-<signedin\|signedout>.jpg`: 48 full-page captures |

**Script changes since revision 1:**
- It now runs both auth states.
- It loads `/search?query=fight` directly.
- The Tab walk no longer stops at the first `body` focus, which caused the revision 1 `/search` undercount.
- It records header right edge, header Sign Out size, TMDB logo load/size, and the number of tabbable stars.

## 4. Automated verification (actual results)

| Command | Result |
|---------|--------|
| `cd frontend && npm run typecheck` | Pass (no errors) |
| `cd frontend && npm run lint` | Pass ("No ESLint warnings or errors") |
| `cd frontend && npm run build` | Pass (compiled; 10/10 static pages) |
| `cd frontend && npm run test` (Vitest) | **35/35 pass**, 14 files. Was 26; +9 in `Nfr004A11yRegressions.test.tsx`. `Footer.test.tsx` updated for the logo. |
| `cd frontend && npm run test:e2e` (Playwright) | **17/17 pass**. 8 existing + 9 in `nfr004-responsive-a11y.spec.ts`. |
| `python3 -m unittest discover -s .claude/hooks -p "test_*.py"` | Pass (19 tests) |
| `python3 .claude/hooks/trace_check.py` | `[guard:trace_check] OK` |
| Regression-test validity | The 9 new Vitest tests were run against the **pre-fix** components: 8 failed as expected. The 9th tests the new `PosterPlaceholder` and cannot exist before the fix. The pre-fix browser measurements in `before-fixes/results.json` show the F-1 overflow (33px) that TC-047 now guards. |
| Not re-run | Backend Maven suites and live `TC-004` (`test:e2e:live`). No backend or proxy code changed in this work. Their last results are in `VERIFY-2026-12-07-final-hardening.md`. |

## 5. Responsive usability — route × viewport × auth-state matrix

Pass criteria: no horizontal scroll; content and controls are visible and usable; no clipped or overlapping text; footer attribution is visible. Agent values are `scrollWidth − innerWidth` (0 = no overflow).

| # | Route | Signed out 375 / 768 / 1280 (agent) | Signed in 375 / 768 / 1280 (agent) | Evidence | Owner (out) 375/768/1280 | Owner (in) 375/768/1280 |
|---|-------|------|------|------|------|------|
| R1 | `/` | 0 / 0 / 0 | 0 / 0 / 0 | `home-*` | ☐ ☐ ☐ | ☐ ☐ ☐ |
| R2 | `/discover` | 0 / 0 / 0 | 0 / 0 / 0 | `discover-*` | ☐ ☐ ☐ | ☐ ☐ ☐ |
| R3 | `/search?query=fight` | 0 / 0 / 0 | 0 / 0 / 0 | `search-*` | ☐ ☐ ☐ | ☐ ☐ ☐ |
| R4 | `/movies/550` | 0 / 0 / 0 | 0 / 0 / 0 (was 33 at 768) | `movies-550-*` | ☐ ☐ ☐ | ☐ ☐ ☐ |
| R5 | `/login` | 0 / 0 / 0 | → `/account`: 0 / 0 / 0 | `login-*` | ☐ ☐ ☐ | ☐ ☐ ☐ |
| R6 | `/register` | 0 / 0 / 0 | → `/account`: 0 / 0 / 0 | `register-*` | ☐ ☐ ☐ | ☐ ☐ ☐ |
| R7 | `/watchlist` | → `/login`: 0 / 0 / 0 | 0 / 0 / 0 (was 33 at 768) | `watchlist-*` | ☐ ☐ ☐ | ☐ ☐ ☐ |
| R8 | `/account` | → `/login`: 0 / 0 / 0 | 0 / 0 / 0 (was 33 at 768) | `account-*` | ☐ ☐ ☐ | ☐ ☐ ☐ |

| # | Check | Agent result | Owner |
|---|-------|--------------|-------|
| R9 | Signed-in header at 768px: Sign Out is visible, on one line, and inside the viewport | Pass. Sign Out right edge 744px (24px margin), height 36px, label "Sign Out", on all signed-in routes. At 1280px the right edge is 1248px. | ☐ |
| R10 | Signed-in header 768–1023px with quick search focused (expands) | Pass. TC-047 sweep in 15px steps, no overflow. | ☐ |
| R11 | At 375px the hamburger replaces the desktop nav in both auth states | Pass (48/48 records) | ☐ |
| R12 | Owner spot-check about 1440–1920px | Not run by agent | ☐ |
| R13 | Owner check with real TMDB posters and backdrops (live stack) | Not run (images blocked in agent run) | ☐ |

## 6. Keyboard accessibility

| # | Route | Check | Agent result | Owner |
|---|-------|-------|--------------|-------|
| K1 | All | Tab reaches every visible interactive element in logical order (navbar → main → footer) | Pass. Tab stops equal the interactive count on every record. The one exception is signed-in `/movies/550`, which has 4 fewer stops; that is the intended effect of BUG-004 (5 stars → 1 stop). `/search` now reaches 18/18 at 768/1280 and 13/13 at 375. | ☐ |
| K2 | All (375) | Mobile toggle opens with Enter; `aria-expanded="true"` | Pass (16/16 mobile records) | ☐ |
| K3 | All (375) | Escape closes the mobile menu and focus returns to the toggle | **Pass** (was Fail). 16/16 records; TC-051. | ☐ |
| K4 | All (768/1280) | Quick search reachable; Enter submits to `/search` | Reachable (Pass). Owner to confirm submit. | ☐ |
| K5 | `/discover` | Genre chip operates with Enter (`aria-pressed="true"`, URL `genreId=28`) | Pass (6/6) | ☐ |
| K6 | `/discover` | Sort select and year filter change by keyboard | Reachable and labelled (Pass). Owner to confirm value change. | ☐ |
| K7 | `/search` | Input, Clear, year filter, Search and result cards reachable and operable | Reachable (Pass). Owner to confirm Clear and pagination. | ☐ |
| K8 | `/movies/550` | Enter on "Watch Trailer" opens the dialog; focus moves to "Close trailer modal" | Pass (6/6) | ☐ |
| K9 | `/movies/550` | Focus stays inside the open trailer dialog | **Pass** (was Fail). 6/6 records; TC-048 (Tab/Shift+Tab, 8 steps). **Owner check needed with a real trailer:** in the agent run the YouTube iframe was blocked, so tabbing *through the YouTube player's own controls* and back out through the focus guard was not tested in a browser. Vitest covers the guard logic. | ☐ |
| K10 | `/movies/550` | Escape closes the dialog; focus returns to "Watch Trailer" | Pass (6/6) | ☐ |
| K11 | `/movies/550` | Watchlist toggle with Enter: `aria-pressed` false→true, label "Add…" → "Remove Fight Club from watchlist" | Pass (signed in 3/3). Signed out: Enter sends the guest to `/login?next=/movies/550`, which is the existing designed behaviour. | ☐ |
| K12 | `/movies/550` | Star picker: one Tab stop; arrow keys move and select; Space selects | **Pass** (was Deviation). Tabbable stars = 1; Space on "4 stars" → `aria-checked="true"`; ArrowRight moves focus. TC-050 covers wrap, Home/End and leaving the group with one Tab. | ☐ |
| K13 | `/movies/550` | Review textarea, Submit, Edit/Delete on own review reachable and operable | Reachable (Pass). TC-046 passes. Owner to confirm CRUD by keyboard. | ☐ |
| K14 | `/login`, `/register` | Fields, show/hide password and Submit reachable; Enter submits | Pass | ☐ |
| K15 | `/watchlist` | Poster link, title link and Remove reachable and operable | Reachable (Pass). TC-039 passes. Owner to confirm Remove → empty state. | ☐ |
| K16 | `/account` | "Browse Movies" and "Sign Out" reachable and operable | Reachable (Pass). Owner to confirm sign-out. | ☐ |

**Script note:** in the signed-out `/movies/550` runs, the watchlist step left the movie page (guest redirect to `/login`), so the later star steps did not run for guests. This is expected because guests see a sign-in prompt instead of the review form. The page-level probes and screenshots were captured on the movie page before that step.

## 7. Focus visibility

| # | Check | Agent result | Owner |
|---|-------|--------------|-------|
| F1 | Every Tab stop shows an outline or ring when focused | Pass. 0 stops without an indicator across 48 records. | ☐ |
| F2 | Indicator is clearly visible on the dark theme (red rings; footer links use the browser default outline) | Needs human visual judgement | ☐ |
| F3 | Focused element is not hidden under the sticky navbar | Needs human visual judgement | ☐ |
| F4 | Focus is visible on the star picker after arrow-key moves | Rings present (`focus-visible:ring-2`). Owner to judge visually. | ☐ |

## 8. Form accessibility

| # | Route | Check | Agent result | Owner |
|---|-------|-------|--------------|-------|
| A1 | All | Every visible field has a programmatic label | Pass (0 unlabelled, 48 records) | ☐ |
| A2 | All | Every interactive element has a non-empty accessible name | Pass (0 unnamed, 48 records) | ☐ |
| A3 | `/login` | Empty submit: `aria-invalid` + linked error + focus on first invalid field | **Pass** (was Fail). 2 invalid, 2 `aria-describedby`, focus on `login-email` (3/3 viewports). | ☐ |
| A4 | `/register` | Empty submit: same | **Pass** (was Fail). 3 invalid, 3 `aria-describedby`, focus on `register-display-name` (3/3). TC-049 also checks focus skips a valid first field. | ☐ |
| A5 | `/login`, `/register` | Screen reader announces the field error when focus lands on the field | Not testable by agent (no screen reader). **Owner check, e.g. VoiceOver Cmd+F5.** | ☐ |
| A6 | `/movies/550` | Star picker `radiogroup` "Star rating"; stars named "N star(s)"; textarea labelled with a 2000-character counter | Pass | ☐ |
| A7 | `/discover`, `/search`, navbar | Sort, year, title search and quick search labelled | Pass | ☐ |
| A8 | `/`, `/discover`, `/search` | Movie-card link names contain no placeholder text | **Pass** (was Fail). e.g. "Fight Club, 1999, TMDB rating 8.1 out of 10"; 0 links named with "No Poster". | ☐ |
| A9 | `/movies/550` | Missing poster is described: `role="img"` "No poster available for Fight Club" | Pass (TC-053) | ☐ |

## 9. TMDB attribution and compliance

| # | Check | Agent result | Owner |
|---|-------|--------------|-------|
| T1 | Footer notice "This product uses the TMDB API but is not endorsed or certified by TMDB." visible on every route, width and state | Pass (48/48) | ☐ |
| T2 | No text claims TMDB endorsement, certification or partnership | Pass (48/48) | ☐ |
| T3 | Official, unmodified TMDB logo shown | **Pass** (was Owner decision). The "Alt short (blue)" SVG from `themoviedb.org/about/logos-attribution` loaded on 48/48 records. Its SHA-256 matches the hash in TMDB's file name; the colour and aspect ratio are untouched. | ☐ |
| T4 | TMDB logo less prominent than the CineVault mark | Pass. Logo 12px tall vs a 32px brand icon plus text; TC-052 asserts this. | ☐ |
| T5 | Attribution renders cleanly at 375px | Pass (`*-375-*.jpg`) | ☐ |

Sources read on 2026-12-07: `themoviedb.org/about/logos-attribution`, `developer.themoviedb.org/docs/faq`, `themoviedb.org/api-terms-of-use` (last updated 2023-10-20). TMDB rules confirmed:
- The logo is required.
- Use approved logos only, without modifying colour or aspect ratio.
- The logo must be less prominent than the application's own mark.
- Use of the logo must not imply endorsement.

No minimum-size or clear-space rule was published on those pages.

## 10. Owner decisions raised by BUG-006 (not implemented)

These need owner or SPEC decisions. The agent did not change approved SPEC wording or add new scope.

| ID | Topic | Observation | Options |
|----|-------|-------------|---------|
| D-1 | Notice wording | The approved SPEC-001 wording matches TMDB's **FAQ**. The binding **API Terms §3** wording is longer: "This [product] uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB." | Keep the FAQ wording, or raise a Change Request to SPEC-001 to adopt the Terms wording. This is a one-line text change. |
| D-2 | Placement | The FAQ says attribution "must be within your application's 'About' or 'Credits' type section". CineVault has no About/Credits page; the notice and logo are in the footer on every page. | Accept footer placement, or approve a new About/Credits page (new scope). |
| D-3 | Caching duration (pre-launch) | API Terms §1.C prohibits caching TMDB information "for longer than 6 months". The short-TTL server caches comply. However, **watchlist snapshots** (`movie_title`, `poster_path`, `release_year`, SPEC-004) persist for as long as the item stays saved. | Owner/legal review before launch. Possible follow-up: refresh or expire snapshots older than 6 months. Not changed here. |
| D-4 | Commercial use (pre-launch) | API Terms §2 requires a separate agreement with TMDB for commercial use. | Confirm before any commercial launch. Already listed under "TMDB and Content Rules" in AGENTS.md. |

## 11. Remaining Section 4 items (cross-referenced)

| # | Section 4 item | Agent / automated evidence | Owner |
|---|----------------|----------------------------|-------|
| S1 | Loading, empty, not-found and provider-error retry states are clear | TC-011, TC-013, TC-018 (Pass) | ☐ |
| S2 | Anonymous users cannot access protected operations or another user's watchlist | Agent: guest `/watchlist` and `/account` redirect to `/login?next=…`. TC-036, TC-037 (last run Pass, backend unchanged). | ☐ |
| S3 | Users cannot modify or delete another user's watchlist or reviews | TC-038, TC-045 (last run Pass, backend unchanged) | ☐ |
| S4 | No secrets in browser bundles, client logs or server logs | `tests/security/bundle-secrets.test.ts` (Pass in this run), TC-032. 0 uncaught page errors in 48 records. | ☐ |

## 12. Production security requirements (maintained, unchanged)

This work changed only frontend UI components, one static public asset, and tests/docs. The production requirements in `VERIFY-2026-12-07-final-hardening.md` still apply before any deployment:
- `COOKIE_SECURE=true`
- a strong `JWT_SECRET` (≥32 characters)
- a real server-side `TMDB_API_KEY`, never exposed to the client
- `OPENAPI_UI_ENABLED=false`
- no committed secrets

The new SVG is a static file with no scripts. No deployment or infrastructure work was started.

## 13. Owner sign-off

| Field | Value |
|-------|-------|
| Reviewer | Human project owner |
| Date | 2026-12-08 |
| Browser(s) / device(s) used | Not recorded in the sign-off |
| Screen reader used (optional) | Not recorded in the sign-off |
| §5 Responsive (both auth states) | ☑ Pass ☐ Fail |
| §6 Keyboard | ☑ Pass ☐ Fail |
| §7 Focus visibility | ☑ Pass ☐ Fail |
| §8 Forms | ☑ Pass ☐ Fail |
| §9 TMDB attribution | ☑ Pass ☐ Fail |
| §10 Decisions D-1 / D-2 / D-3 / D-4 | D-1 adopted (CHORE-012). D-2–D-4 remain open in the CHORE-016 compliance handoff; they did not block this sign-off |
| §11 Other Section 4 items | ☑ Pass ☐ Fail |
| Decision | ☑ Promote NFR-004 to Verified ☐ Keep Approved pending further work |
| Notes | Passed including the updated 768px navbar and footer from Increment D |

## Decision

**`NFR-004` is `Verified`** after the owner's manual sign-off on 2026-12-08 (§13). Before that, the AI verifier did not promote it; all agent-measurable checks passed after `BUG-001`–`BUG-007`. Items only a human can judge are marked "Owner check" (K9 with a live trailer, A5 screen reader, F2–F4 visual focus, R12–R13).

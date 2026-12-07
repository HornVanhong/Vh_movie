# Verification Report — NFR-004 Manual Acceptance Checklist (Section 4)

> **Date:** 2026-12-07
> **Requirement IDs:** NFR-004 (related: TC-006, TC-007, TC-011, TC-013)
> **SPEC:** SPEC-001, SPEC-002, SPEC-004, SPEC-005
> **Task:** CHORE-011
> **Verifier:** AI verifier (agent pre-check). **Owner manual review: pending.**
> **Result:** **Awaiting owner review.** The agent pre-check found 1 responsive defect and 5 accessibility or compliance findings (see §9). `NFR-004` stays **`Approved`**. It is **not** `Verified`.

## 1. Purpose and rules

This document is the Section 4 manual acceptance checklist from `docs/tests/TEST-PLAN.md`, organised across all 8 routes, for the owner to review.

- **Agent result** columns hold what the AI verifier measured in a real Chromium browser with keyboard input. The evidence is in `docs/verify/evidence/NFR-004/`.
- **Owner result** columns are blank on purpose. Only the owner fills them in.
- `NFR-004` may be promoted to `Verified` only after the owner completes §3–§8 and signs §11.
- No application code was changed for this task. The findings in §9 are proposals only. Fixing them is a development task and needs owner authorisation.

## 2. Environment and method

| Item | Value |
|------|-------|
| Commit under test | `307fa06` (frontend rebuilt with `npm run build` before the run) |
| Server | `npm run start -- -H 127.0.0.1 -p 3000` (Next.js 15 production build) |
| Browser | Playwright Chromium (`@playwright/test` from `frontend/node_modules`) |
| API | `/api/v1/**` intercepted in the browser with synthetic fixtures, the same approach as `frontend/tests/e2e/*`. TMDB image and YouTube iframe requests were blocked, so posters show the "No Poster" fallback. |
| Auth state | Guest for `/`, `/discover`, `/search`, `/login`, `/register`. Signed in as a synthetic `USER` for `/movies/550`, `/watchlist`, `/account`. Guest redirects for protected routes were checked separately. |
| Viewports | `375×812` (mobile), `768×1024` (tablet), `1280×800` (desktop) |
| Script | `docs/verify/evidence/NFR-004/agent-precheck-audit.cjs` (run: `node docs/verify/evidence/NFR-004/agent-precheck-audit.cjs <out-dir>` with the frontend server running) |
| Raw results | `docs/verify/evidence/NFR-004/results.json` (24 route×viewport records + 2 redirect checks) |
| Screenshots | `docs/verify/evidence/NFR-004/<route>-<viewport>.jpg` (24 full-page captures) |

**What the script measures on each route and viewport:**
- Horizontal overflow: `scrollWidth − innerWidth`.
- An accessible name on every visible interactive element.
- A programmatic label on every form field.
- A full Tab walk that records each stop and whether it shows a focus indicator (outline or ring).
- The footer TMDB notice and mark.
- Any text that implies TMDB endorsement.
- Uncaught page errors.
- Keyboard scenarios for each route.

**Owner method (suggested):** use a real browser with DevTools device mode at the 3 widths, a mouse-free keyboard pass (Tab / Shift+Tab / Enter / Space / Escape / arrows), and optionally VoiceOver (macOS: Cmd+F5) for the form-error and modal items.

## 3. Responsive usability — route × viewport matrix

Pass criteria: no horizontal scroll; all content and controls are visible and usable; text does not clip or overlap; the footer attribution is visible.

| # | Route | State | 375 agent | 768 agent | 1280 agent | Evidence | 375 owner | 768 owner | 1280 owner |
|---|-------|-------|-----------|-----------|------------|----------|-----------|-----------|------------|
| R1 | `/` | Guest | Pass (overflow 0) | Pass (0) | Pass (0) | `home-*.jpg` | ☐ | ☐ | ☐ |
| R2 | `/discover` | Guest | Pass (0) | Pass (0) | Pass (0) | `discover-*.jpg` | ☐ | ☐ | ☐ |
| R3 | `/search` (query "fight") | Guest | Pass (0) | Pass (0) | Pass (0) | `search-*.jpg` | ☐ | ☐ | ☐ |
| R4 | `/movies/550` | Signed in | Pass (0) | **Fail (33px overflow, F-1)** | Pass (0) | `movies-550-*.jpg` | ☐ | ☐ | ☐ |
| R5 | `/login` | Guest | Pass (0) | Pass (0) | Pass (0) | `login-*.jpg` | ☐ | ☐ | ☐ |
| R6 | `/register` | Guest | Pass (0) | Pass (0) | Pass (0) | `register-*.jpg` | ☐ | ☐ | ☐ |
| R7 | `/watchlist` | Signed in | Pass (0) | **Fail (33px overflow, F-1)** | Pass (0) | `watchlist-*.jpg` | ☐ | ☐ | ☐ |
| R8 | `/account` | Signed in | Pass (0) | **Fail (33px overflow, F-1)** | Pass (0) | `account-*.jpg` | ☐ | ☐ | ☐ |

Additional responsive checks:

| # | Check | Agent result | Owner |
|---|-------|--------------|-------|
| R9 | At 375px the desktop nav is replaced by the hamburger toggle, and the mobile menu lists every primary link | Pass (all 8 routes) | ☐ |
| R10 | Owner spot-check at about 1440–1920px (NFR says "1280px+"): layout stays centred and readable | Not run by agent | ☐ |
| R11 | Owner check with real TMDB posters and backdrops (live stack): images do not cause layout shift or overflow | Not run (images blocked in pre-check) | ☐ |

## 4. Keyboard accessibility

Pass criteria: every interactive control can be reached with Tab and operated with Enter or Space (or arrow keys where the pattern expects them). There are no keyboard traps. Escape closes overlays.

| # | Route | Check | Agent result | Owner |
|---|-------|-------|--------------|-------|
| K1 | All | Tab walk reaches every visible interactive element in a logical order (navbar → main → footer) | Pass. Stops = interactive count on every route and viewport. On `/search` the scripted walk stopped early (10 stops); a follow-up manual walk reached all 18 controls including result cards. | ☐ |
| K2 | All (375) | The mobile menu toggle opens with Enter and sets `aria-expanded="true"` | Pass (8/8 routes) | ☐ |
| K3 | All (375) | Escape closes the open mobile menu | **Fail.** The menu stays open; it closes only through the toggle (F-5). | ☐ |
| K4 | All (768/1280) | Navbar quick-search (`role="search"`) is reachable and Enter submits to `/search` | Reachable (Pass). Submit to be confirmed by owner. | ☐ |
| K5 | `/discover` | Genre chip operates with Enter (`aria-pressed="true"`, URL gets `genreId`) | Pass (all 3 viewports) | ☐ |
| K6 | `/discover` | Sort select and year filter can be changed with the keyboard | Reachable and labelled (Pass). Value change to be confirmed by owner. | ☐ |
| K7 | `/search` | Title input, Clear search, year filter, Search button and result cards are reachable and operable | Pass (reachable). Owner to confirm Clear and pagination. | ☐ |
| K8 | `/movies/550` | "Watch Trailer" opens the modal with Enter, and focus moves to "Close trailer modal" | Pass | ☐ |
| K9 | `/movies/550` | Trailer modal keeps focus inside while open | **Fail.** After Close → iframe, Tab moves to navbar links behind the modal (F-2). | ☐ |
| K10 | `/movies/550` | Escape closes the trailer modal, and focus returns to "Watch Trailer" | Pass | ☐ |
| K11 | `/movies/550` | Watchlist toggle operates with Enter. `aria-pressed` goes false→true and the label changes "Add…" → "Remove Fight Club from watchlist" | Pass | ☐ |
| K12 | `/movies/550` | Star picker operates with the keyboard (Space on "4 stars" → `aria-checked="true"`) | Pass (operable) | ☐ |
| K13 | `/movies/550` | Star picker follows the ARIA radio-group pattern (single Tab stop, arrow keys move selection) | **Deviation.** 5 separate Tab stops, and arrow keys do nothing (F-4). | ☐ |
| K14 | `/movies/550` | Review textarea and Submit, plus Edit/Delete on your own review, are reachable and operable | Reachable (Pass). Owner to confirm the create/edit/delete cycle. | ☐ |
| K15 | `/login`, `/register` | All fields, the show/hide password toggle and Submit are reachable, and Enter submits | Pass | ☐ |
| K16 | `/watchlist` | Movie link and Remove control are reachable and operable | Reachable (Pass). Owner to confirm Remove → empty state. | ☐ |
| K17 | `/account` | "Browse Movies" and "Sign Out" are reachable and operable | Reachable (Pass). Owner to confirm sign-out. | ☐ |

## 5. Focus visibility

Pass criteria: every focused control shows a clearly visible indicator with enough contrast against the dark theme, and the indicator is not clipped.

| # | Check | Agent result | Owner |
|---|-------|--------------|-------|
| F1 | Every Tab stop on all 8 routes × 3 viewports shows an outline or ring when focused | Pass. 0 stops without an indicator across 24 runs (`stopsWithoutIndicator: []`). | ☐ |
| F2 | The indicator is visually distinct on the dark background. Red `ring-red-500` is used on most controls; footer links rely on the browser default outline. | Needs human visual judgement | ☐ |
| F3 | The focused element scrolls into view and is not hidden under the sticky navbar | Needs human visual judgement | ☐ |
| F4 | Focus is visible inside the trailer modal (Close and trailer chips) | Pass (Close button has `focus-visible:ring-2`) | ☐ |

## 6. Form accessibility

Pass criteria: every field has a programmatic label, errors are shown as text, errors are linked to their field and announced, and invalid state is exposed.

| # | Route | Check | Agent result | Owner |
|---|-------|-------|--------------|-------|
| A1 | All | Every visible `input`, `select` and `textarea` has a `<label>`, `aria-label` or `aria-labelledby` | Pass (0 unlabelled fields across 24 runs) | ☐ |
| A2 | All | Every interactive element has a non-empty accessible name | Pass (0 unnamed). Note: movie-card links are named "No Poster 8.1 Fight Club" when there is no poster (F-7). | ☐ |
| A3 | `/login` | Submitting empty sets `aria-invalid="true"` and shows error text | Pass (2 fields `aria-invalid`, text shown) | ☐ |
| A4 | `/register` | Submitting empty sets `aria-invalid="true"` and shows error text | Pass (3 fields `aria-invalid`, text shown) | ☐ |
| A5 | `/login`, `/register` | Field error text is linked to its field (`aria-describedby`) and announced, and focus moves to the first invalid field | **Fail.** Not linked (0 `aria-describedby`), no live region for field errors, focus stays on Submit (F-3). Server/API errors *do* use `role="alert"`. | ☐ |
| A6 | `/movies/550` | Star picker is a labelled `radiogroup` ("Star rating"); each star is named "N star(s)"; review textarea labelled "Review notes (optional)" with a 2000-character counter | Pass | ☐ |
| A7 | `/discover`, `/search` | Sort select ("Sort movies by"), year filter ("Filter by release year") and title search ("Movie title search") are labelled | Pass | ☐ |
| A8 | Navbar | Quick search labelled "Quick search movies" inside `role="search"` | Pass | ☐ |

## 7. TMDB attribution and compliance

Pass criteria: the required TMDB notice and logo are shown, they follow TMDB's current API terms and logo guidelines, and nothing implies TMDB endorsement.

| # | Check | Agent result | Owner |
|---|-------|--------------|-------|
| T1 | Footer text "This product uses the TMDB API but is not endorsed or certified by TMDB." is visible on all 8 routes at all 3 viewports | Pass (24/24) | ☐ |
| T2 | No page text claims TMDB endorsement, certification or partnership | Pass (24/24) | ☐ |
| T3 | The TMDB mark follows TMDB's logo rules | **Owner decision (F-6).** The footer shows a styled text badge "TMDB", not an official TMDB logo asset. The owner should compare it with TMDB's current attribution/logo guidelines before launch. | ☐ |
| T4 | The CineVault brand is more prominent than the TMDB mark | Pass (visual, from screenshots) | ☐ |
| T5 | Attribution renders cleanly at 375px (wraps, not clipped) | Pass (`*-375.jpg`) | ☐ |

## 8. Remaining Section 4 items (cross-referenced to automated evidence)

These are on the Section 4 list in `TEST-PLAN.md`. Automated tests already cover them; the owner confirms during the manual pass.

| # | Section 4 item | Agent / automated evidence | Owner |
|---|----------------|----------------------------|-------|
| S1 | Loading skeletons, empty, not-found and provider-error retry states are clear | TC-011, TC-013, TC-018 (Vitest + Playwright, Pass) | ☐ |
| S2 | Anonymous users cannot access protected operations or another user's watchlist | Agent: guest `/watchlist` → `/login?next=/watchlist`, `/account` → `/login?next=/account`. Backend: TC-036, TC-037 (Pass). | ☐ |
| S3 | Users cannot modify or delete another user's watchlist or reviews | TC-038, TC-045 (Pass) | ☐ |
| S4 | No secrets in browser bundles, client logs or server logs | TC-032 (Pass), `VERIFY-2026-12-07-final-hardening.md`. Agent run: 0 uncaught page errors. | ☐ |

## 9. Findings (proposed, not fixed)

None of these were fixed. Each would need an owner-approved `BUG-###` task before any code changes.

| ID | Severity (proposed) | Routes / viewport | Finding | Suggested direction |
|----|---------------------|-------------------|---------|---------------------|
| F-1 | **High: blocks NFR-004 as written** | `/movies/550`, `/watchlist`, `/account` (any signed-in page) at 768px | The signed-in desktop navbar group (`hidden md:flex`: user button + Sign Out) ends at x=801 in a 768px viewport. This causes 33px of horizontal scroll, and "Sign Out" wraps onto 2 lines and is clipped. Guests at 768px are not affected. Evidence: `account-768.jpg`. TC-006 did not catch this because its viewport tests run as a guest. | Switch to the hamburger menu below `lg`, or shrink/hide the quick-search box at `md` when signed in. Add a signed-in 768px case to TC-006. |
| F-2 | Medium | `/movies/550` (all) | The trailer dialog has `aria-modal="true"`, but focus is not trapped: Tab leaves the dialog to page content behind it. | Add a Tab/Shift+Tab focus loop inside `TrailerModal`, or make the background `inert`. |
| F-3 | Medium | `/login`, `/register` | Client-side field errors are visible and `aria-invalid` is set, but the error `<p>` is not linked to its field with `aria-describedby`, it is not announced, and focus is not moved to the first invalid field. | Add `id` + `aria-describedby`, and focus the first invalid field on submit. |
| F-4 | Low | `/movies/550` | `StarRatingInput` uses `role="radiogroup"`/`radio` but gives 5 Tab stops and no arrow-key handling. It works, but it does not match the ARIA pattern that screen-reader users expect. | Use a roving `tabIndex` with Left/Right arrow keys, or use native radio inputs. |
| F-5 | Low | All at 375px | Escape does not close the open mobile menu. | Close on Escape and return focus to the toggle. |
| F-6 | Owner decision | All (footer) | The TMDB mark is a text badge, not an official TMDB logo asset. The footer also puts `aria-label` on a plain `<span>`, which screen readers may ignore. | The owner confirms what TMDB's current terms require. If a logo is required, use the official asset as TMDB's guidelines specify. |
| F-7 | Low | `/`, `/discover`, `/search` | Movie-card link names include the placeholder and score ("No Poster 8.1 Fight Club"). | Give the link `aria-label={title}`, or hide the placeholder text from assistive technology. |

**Agent recommendation:** at least **F-1** should be fixed and re-checked before `NFR-004` is promoted, because it breaks the requirement's own "core journeys work at 768px" criterion. The owner decides whether F-2–F-7 block acceptance or become follow-ups.

## 10. Production security requirements (maintained, unchanged)

This task changed no code, configuration or infrastructure. The production requirements documented in `VERIFY-2026-12-07-final-hardening.md` still apply before any deployment:
- `COOKIE_SECURE=true`
- a strong `JWT_SECRET` (≥32 characters)
- a real server-side `TMDB_API_KEY`, never exposed to the client
- `OPENAPI_UI_ENABLED=false`
- no secrets committed

No deployment or infrastructure work was started.

## 11. Owner sign-off

| Field | Value |
|-------|-------|
| Reviewer | |
| Date | |
| Browser(s) / device(s) used | |
| Screen reader used (optional) | |
| §3 Responsive | ☐ Pass ☐ Fail |
| §4 Keyboard | ☐ Pass ☐ Fail |
| §5 Focus visibility | ☐ Pass ☐ Fail |
| §6 Forms | ☐ Pass ☐ Fail |
| §7 TMDB attribution | ☐ Pass ☐ Fail |
| §8 Other Section 4 items | ☐ Pass ☐ Fail |
| Findings accepted as follow-ups (IDs) | |
| Findings that must be fixed before Verified (IDs) | |
| Decision | ☐ Promote NFR-004 to Verified ☐ Keep Approved pending fixes |
| Notes | |

## Decision

`NFR-004` remains **`Approved`**. The AI verifier does not promote it. Promotion requires the owner to complete and sign §11. Given F-1, the agent recommends a fix-and-recheck cycle first, which needs owner authorisation.

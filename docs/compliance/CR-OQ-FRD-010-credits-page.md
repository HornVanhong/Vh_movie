# Change Request OQ-FRD-010 — Dedicated `/credits` page

> **Task:** CHORE-013 · **Owner decision:** D-2 (2026-12-07)
> **Affects:** NFR-004, SPEC-001 (UI shell), TEST-PLAN, traceability
> **Status:** **Proposed — reviewed (CHORE-016), awaiting owner approval.** Nothing in this CR has been implemented. Approved requirement and SPEC text are unchanged until the owner approves.
> **Revision 2 (CHORE-016):** checked against TMDB's rules (§7). Added acceptance criteria AC-4–AC-9, tightened TC-054–056, and added TC-057.

## 1. Why

TMDB's developer FAQ says attribution "must be within your application's 'About' or 'Credits' type section". CineVault currently shows the notice and logo only in the global footer. The owner decided (D-2) to add a dedicated Credits page and a footer link to it.

## 2. Proposed scope (minimal)

| Item | Proposal |
|------|----------|
| Route | `/credits`. A static Next.js App Router page (`frontend/src/app/credits/page.tsx`): server component, no API calls, no auth. Page `<title>`: "Credits · CineVault". |
| Heading | `<h1>Credits</h1>` |
| TMDB section | `<h2>Movie data and images</h2>`, then: (1) the official TMDB "Alt short (blue)" SVG already in `frontend/public/attribution/`, unmodified, with alt text "TMDB (The Movie Database) logo"; (2) the attribution notice from the shared constant `TMDB_ATTRIBUTION_NOTICE` (D-1 wording); (3) a text link "Visit The Movie Database (TMDB)" to `https://www.themoviedb.org/` with `rel="noopener noreferrer"`. It opens in the same tab, so no new-window surprise. |
| Logo prominence | On `/credits` the TMDB logo stays smaller than the CineVault brand mark in the header, as TMDB's FAQ and API Terms §3 require. A proposed size of 20px tall is suggested, against the 32px brand icon plus text. |
| Footer | Add a "Credits" link to the existing footer link group (Home · Discover · Search · **Credits**), on every page. The footer notice and logo stay as they are. |
| Navbar | No change. |
| Out of scope | Credits for other sources (for example YouTube trailers), legal/privacy pages, and backend changes. Any of these would need a separate CR. |

## 3. Proposed requirement amendment (NFR-004)

| | Text |
|-|------|
| **Current (Approved)** | "…TMDB attribution notice and logo/credit rules shall be rendered cleanly without claiming TMDB endorsement." |
| **Proposed** | "…TMDB attribution notice and logo/credit rules shall be rendered cleanly without claiming TMDB endorsement. A dedicated `/credits` page, linked from the global footer on every page, shall show the official TMDB logo, the TMDB API Terms attribution notice, and a link to TMDB." |

Proposed acceptance criteria:
- **AC-1 Footer link.** **Given** any page, **when** a visitor activates the footer "Credits" link by mouse or keyboard, **then** `/credits` opens.
- **AC-2 Content and layout.** **Given** `/credits`, **when** it renders at 375, 768 and 1280px, signed in or out, **then** it shows the official TMDB logo (unmodified, smaller than the CineVault mark), the exact notice text, and a working link to `https://www.themoviedb.org/`, with no horizontal overflow.
- **AC-3 Accessibility.** **Given** `/credits`, **when** it is read by assistive technology, **then** it has one `h1`, a labelled logo image, and a link with a descriptive name.

Added after review (§7):
- **AC-4 Logo unmodified.** **Given** `/credits`, **when** the logo renders, **then** it is the committed official asset (SHA-256 `8e7b30f7…95f6c`), its aspect ratio is preserved (width auto from height), and no CSS `filter`, `transform`, `opacity < 1` or recolouring is applied.
- **AC-5 No endorsement wording.** **Given** `/credits`, **when** its text is read, **then** it contains no wording implying TMDB endorsement, partnership or official status (for example "official partner", "powered by TMDB", "approved by TMDB" outside the notice).
- **AC-6 Notice next to logo.** **Given** `/credits`, **then** the notice is in the same section as the logo, so the logo's use is clearly qualified as non-endorsed (Terms §3).
- **AC-7 Static and public.** **Given** any auth state, **or** the `/api/v1` backend or TMDB being unavailable, **when** `/credits` is requested, **then** it renders fully (it makes no API calls).
- **AC-8 Footer everywhere.** **Given** each of the 9 routes (the 8 existing routes plus `/credits`), at 375/768/1280px, signed in or out, **then** the footer still shows the notice and logo **and** a "Credits" link that is reachable by Tab, has a visible focus indicator, and opens `/credits`.
- **AC-9 Link.** **Given** the TMDB link, **then** its `href` is exactly `https://www.themoviedb.org/`, it has `rel="noopener noreferrer"`, and its accessible name is "Visit The Movie Database (TMDB)".

## 4. Proposed SPEC-001 addendum

Add under "Global Shell":
> - `Credits` page (`app/credits/page.tsx`): static server component with an `h1` "Credits", the official TMDB SVG logo (`/attribution/tmdb-logo-alt-short-blue.svg`, unmodified, smaller than the brand mark), `TMDB_ATTRIBUTION_NOTICE`, and a link to `https://www.themoviedb.org/`. The `Footer` link group includes "Credits".

## 5. Proposed test cases (to be added to TEST-PLAN and traceability on approval)

| TC | Level | Steps | Expected |
|----|-------|-------|----------|
| TC-054 | unit (Vitest) | Render the Credits page | Exactly one `h1` "Credits"; image named "TMDB (The Movie Database) logo" with `src` `/attribution/tmdb-logo-alt-short-blue.svg`; notice equals `TMDB_ATTRIBUTION_NOTICE` and is in the same section as the logo (AC-6); link `href="https://www.themoviedb.org/"`, `rel="noopener noreferrer"`, name "Visit The Movie Database (TMDB)" (AC-9); no endorsement phrases (AC-5) |
| TC-055 | e2e (Playwright) | On each of the 9 routes at 375/768/1280, signed in and out: Tab to the footer "Credits" link, check its focus indicator, press Enter | Link reachable, `:focus-visible` with an outline or ring, `/credits` opens; footer notice and logo still present (AC-8) |
| TC-056 | e2e (Playwright) | Add `/credits` to the TC-047 matrix. On `/credits` read the logo's computed style and size; fetch the asset and hash it. | No horizontal overflow; logo height smaller than the header brand mark; `filter: none`, `transform: none`, `opacity: 1`, rendered width/height ratio within 1% of 273.42:35.52; asset `200 image/svg+xml` with SHA-256 `8e7b30f7…95f6c` (AC-4) |
| TC-057 | e2e (Playwright) | Load `/credits` with every `/api/v1/**` request aborted, signed out | Page renders `h1`, logo, notice and link; no `/api/v1` request is required for content (AC-7) |

## 6. Impact

- **Files (on approval):**
  - new `frontend/src/app/credits/page.tsx`
  - `frontend/src/components/layout/Footer.tsx` (one link)
  - new or extended tests in `frontend/tests/components/` and `frontend/tests/e2e/nfr004-responsive-a11y.spec.ts` (TC-054–TC-057)
  - SPEC-001, TEST-PLAN, traceability, FRD change log
- **Backend / API / database:** none.
- **NFR-004 manual checklist:** grows from 8 to **9 routes**. The owner's acceptance checklist (§5–§9 of `VERIFY-2026-12-07-nfr004-manual-acceptance.md`) would gain a `/credits` row. NFR-004 stays `Approved` either way.
- **Effort:** small (one static page, one link, four TCs).

## 7. Review against TMDB requirements (CHORE-016)

Sources: TMDB API Terms of Use (2023-10-20) §1.C and §3, developer FAQ, and the logos & attribution page, read on 2026-12-07.

| TMDB requirement | Source | Proposal | Result |
|------------------|--------|----------|--------|
| Show the attribution notice "prominently" | Terms §3 | Exact D-1 wording on `/credits` **and** kept in the footer on every page | Meets |
| Attribution "within your application's 'About' or 'Credits' type section" | FAQ | Dedicated `/credits` page | Meets (this is the reason for the CR) |
| "You must use the TMDB logo" | Terms §3; FAQ | Official "Alt short (blue)" SVG on `/credits` and in the footer | Meets |
| Use "one of our approved logos" | FAQ | Asset downloaded from the logos page; hash matches TMDB's filename | Meets |
| Logo "should not be modified in color, aspect ratio, flipped or rotated" | FAQ | Not stated before this review | **Gap → AC-4 / TC-056** |
| Logo "less prominent than the logo or mark that primarily describes" the app | FAQ; Terms §3 | Logo about 20px tall vs the 32px CineVault mark plus wordmark in the header | Meets; tested by TC-056 |
| Logo use must not imply endorsement | FAQ; Terms §3 | Notice next to the logo; no partnership wording | **Gap made explicit → AC-5, AC-6 / TC-054** |
| Do not use TMDB "in a manner that is confusing or misleading as to the source" | Terms §1.C | Page credits TMDB as the source of movie data and images | Meets |
| Link to TMDB | Not required by TMDB (owner request) | `https://www.themoviedb.org/` text link | Meets the owner request; AC-9 |
| Minimum logo size or clear space | Not published on the pages read | — | No rule to test; R12 visual check by the owner |

Footer navigation: the existing footer link group (Home · Discover · Search) gains "Credits". The footer is inside `app/layout.tsx`, so it appears on every route including `/credits` and the error/not-found pages. Footer links currently rely on the browser's default focus outline (agent audit F1: indicator present). TC-055 asserts this for the new link.

Coverage check: TC-054–057 cover AC-1–AC-9. The 9-route matrix replaces the 8-route matrix in TC-047 for overflow. On approval, the NFR-004 owner checklist gains a `/credits` row in §5 (responsive), §6 (keyboard: K-row for the footer link and TMDB link) and §9 (attribution).

**Open points for the owner:**
- (a) Whether the TMDB link may also be the logo itself. The proposal keeps a separate text link for a clearer accessible name.
- (b) Whether the mobile navigation menu should also list "Credits". Not proposed; footer only, per D-2.

## 8. Owner approval

| Field | Value |
|-------|-------|
| Decision | ☐ Approve as proposed ☐ Approve with changes ☐ Reject |
| Changes requested | |
| Approved by / date | |

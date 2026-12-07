# Change Request OQ-FRD-010 — Dedicated `/credits` page

> **Task:** CHORE-013 · **Owner decision:** D-2 (2026-12-07)
> **Affects:** NFR-004, SPEC-001 (UI shell), TEST-PLAN, traceability
> **Status:** **Proposed — awaiting owner approval.** Nothing in this CR has been implemented. Approved requirement and SPEC text are unchanged until the owner approves.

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
- **Given** any page, **when** a visitor activates the footer "Credits" link by mouse or keyboard, **then** `/credits` opens.
- **Given** `/credits`, **when** it renders at 375, 768 and 1280px, signed in or out, **then** it shows the official TMDB logo (unmodified, smaller than the CineVault mark), the exact notice text, and a working link to `https://www.themoviedb.org/`, with no horizontal overflow.
- **Given** `/credits`, **when** it is read by assistive technology, **then** it has one `h1`, a labelled logo image, and a link with a descriptive name.

## 4. Proposed SPEC-001 addendum

Add under "Global Shell":
> - `Credits` page (`app/credits/page.tsx`): static server component with an `h1` "Credits", the official TMDB SVG logo (`/attribution/tmdb-logo-alt-short-blue.svg`, unmodified, smaller than the brand mark), `TMDB_ATTRIBUTION_NOTICE`, and a link to `https://www.themoviedb.org/`. The `Footer` link group includes "Credits".

## 5. Proposed test cases (to be added to TEST-PLAN and traceability on approval)

| TC | Level | Steps | Expected |
|----|-------|-------|----------|
| TC-054 | unit (Vitest) | Render the Credits page | `h1` "Credits"; image named "TMDB (The Movie Database) logo" with the official asset `src`; exact D-1 notice text; link to `https://www.themoviedb.org/` |
| TC-055 | e2e (Playwright) | From `/`, Tab to the footer "Credits" link and press Enter; repeat the footer link check on all 8 existing routes | `/credits` opens; footer link present and keyboard-reachable everywhere |
| TC-056 | e2e (Playwright) | Add `/credits` to the TC-047 route list (375/768/1280 × signed in/out) | No horizontal overflow; logo height smaller than the brand mark; logo asset returns `200 image/svg+xml` |

## 6. Impact

- **Files (on approval):**
  - new `frontend/src/app/credits/page.tsx`
  - `frontend/src/components/layout/Footer.tsx` (one link)
  - new or extended tests in `frontend/tests/components/` and `frontend/tests/e2e/nfr004-responsive-a11y.spec.ts`
  - SPEC-001, TEST-PLAN, traceability, FRD change log
- **Backend / API / database:** none.
- **NFR-004 manual checklist:** grows from 8 to **9 routes**. The owner's acceptance checklist (§5–§9 of `VERIFY-2026-12-07-nfr004-manual-acceptance.md`) would gain a `/credits` row. NFR-004 stays `Approved` either way.
- **Effort:** small (one static page, one link, three TCs).

## 7. Owner approval

| Field | Value |
|-------|-------|
| Decision | ☐ Approve as proposed ☐ Approve with changes ☐ Reject |
| Changes requested | |
| Approved by / date | |

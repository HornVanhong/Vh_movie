# TMDB Compliance Register

> **Last Updated:** 2026-12-07 · **Tasks:** CHORE-012–CHORE-015 · **Owner decisions:** D-1–D-4
> **Purpose:** one place for every TMDB rule CineVault must follow, its current status, the evidence, and open decisions. This register is not legal advice. Pre-launch items need owner sign-off.

## 1. Sources

All three were read on 2026-12-07:

| Source | URL | Notes |
|--------|-----|-------|
| TMDB API Terms of Use | `https://www.themoviedb.org/api-terms-of-use` | Last updated 2023-10-20. **Binding.** |
| Developer FAQ | `https://developer.themoviedb.org/docs/faq` | |
| Logos & attribution | `https://www.themoviedb.org/about/logos-attribution` | |

Re-check these pages before launch; TMDB can change them.

## 2. Rule register

| # | Rule (source) | Status | Evidence / document |
|---|---------------|--------|---------------------|
| C-1 | Attribution notice, placed "prominently" (Terms §3) | **Done (D-1).** The footer on every page shows the Terms wording: "This website uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB." | Commit `6873424`; `frontend/src/lib/attribution.ts`; `evidence/TMDB-COMPLIANCE/footer-d1-*.png` |
| C-2 | Use an approved TMDB logo, unmodified (FAQ; Terms §3) | **Done (BUG-006).** Official "Alt short (blue)" SVG; SHA-256 matches TMDB's published filename hash | Commit `0de587f`; TC-052 |
| C-3 | Logo less prominent than the app's own mark (FAQ; Terms §3) | **Done.** 12px logo vs 32px brand icon plus text | TC-052 |
| C-4 | No implied endorsement (FAQ; Terms §1.C, §3) | **Done.** Notice present; no endorsement wording (48/48 audit records) | `VERIFY-2026-12-07-nfr004-manual-acceptance.md` §9 |
| C-5 | Attribution within an "About"/"Credits" section (FAQ) | **Proposed (D-2).** `/credits` page CR awaiting owner approval | `CR-OQ-FRD-010-credits-page.md` |
| C-6 | Do not cache any TMDB information > 6 months (Terms §1.C) | **Open (D-3).** Server memory caches comply (≤ 24h). **Watchlist snapshots are kept with no time limit.** Next.js image cache retention is unbounded or unverified. | `TMDB-DATA-RETENTION-PROPOSAL.md`; written TMDB clarification pending (`TMDB-CLARIFICATION-REQUEST-DRAFT.md`) |
| C-7 | Do not use TMDB as an image hosting service; no derivatives (Terms §1.C) | **Open (D-3).** Images are currently proxied, re-encoded and served from CineVault's origin via `/_next/image`. Proposal I-B loads them directly from `image.tmdb.org`. | `TMDB-DATA-RETENTION-PROPOSAL.md` §2 P-4, §3.2 |
| C-8 | Purge all TMDB content on termination (Terms §1.D) | **Open (D-3).** Runbook proposed | `TMDB-DATA-RETENTION-PROPOSAL.md` §3.3 |
| C-9 | Commercial use requires a written agreement (Terms §2) | **Open (D-4).** No commercial authorization is assumed; owner questions prepared | `TMDB-COMMERCIAL-USE-QUESTIONS.md` |
| C-10 | API key server-side only; never in client bundles | **Done.** Verified in earlier phases | `bundle-secrets.test.ts`; TC-032; `VERIFY-2026-12-07-final-hardening.md` |
| C-11 | Do not scrape TMDB pages instead of using the API | **Done.** Backend uses the TMDB REST API client only | SPEC-002; `RestClientTmdbClient` |

## 3. Owner decisions

| ID | Decision (2026-12-07) | Outcome |
|----|-----------------------|---------|
| D-1 | Adopt the API Terms §3 wording | Implemented (`CHORE-012`, commit `6873424`). FRD OQ-FRD-009 resolved; SPEC-001 updated. |
| D-2 | Authorize a CR for a `/credits` page plus a footer link | CR written (`CHORE-013`); **awaiting approval**, not implemented |
| D-3 | Do not ignore the 6-month rule; audit, propose, and seek written clarification | Audit and proposal written (`CHORE-014`); clarification **draft ready for the owner to send** |
| D-4 | Document the commercial-use restriction and prepare questions; do not assume authorization | Written (`CHORE-015`); **awaiting owner answers** |

## 4. Correspondence log with TMDB

| Date | Channel | Topic | Status |
|------|---------|-------|--------|
| — | — | D-3 clarification (Q1–Q4); optionally D-4 | Not sent. Draft ready. |

## 5. Pre-launch compliance gate (proposed)

Before any public launch:
- C-5 is decided.
- C-6, C-7 and C-8 are implemented or confirmed in writing by TMDB.
- C-9 is answered.
- The sources in §1 have been re-checked.

This works alongside the production security requirements in `VERIFY-2026-12-07-final-hardening.md`.

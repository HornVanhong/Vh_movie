# TMDB Compliance Register

> **Last Updated:** 2026-12-07 (revision 2, CHORE-016) · **Tasks:** CHORE-012–CHORE-016 · **Owner decisions:** D-1–D-4
> **Purpose:** one place for every TMDB rule VH Movie must follow, how it is implemented today, the evidence, the risk, the action required, and the owner's approval status.
> **Rule for this register:** an item is marked **Compliant** only when it is implemented and has evidence. Anything waiting for an owner decision or a TMDB answer is **Open**. This is not legal advice.

## 1. Sources

All three were read on 2026-12-07:

| Source | URL | Notes |
|--------|-----|-------|
| TMDB API Terms of Use | `https://www.themoviedb.org/api-terms-of-use` | Last updated 2023-10-20. **Binding.** |
| Developer FAQ | `https://developer.themoviedb.org/docs/faq` | |
| Logos & attribution | `https://www.themoviedb.org/about/logos-attribution` | |

Re-check these pages before launch; TMDB can change them.

## 2. Rule register

| # | Requirement (source) | Current implementation | Evidence | Risk | Required action | Status / owner approval |
|---|----------------------|------------------------|----------|------|-----------------|--------------------------|
| C-1 | Attribution notice, placed "prominently" (Terms §3) | Footer on every page: "This website uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB." (shared constant `TMDB_ATTRIBUTION_NOTICE`) | Commit `6873424`; `Footer.test.tsx`; TC-052; `shell.spec.ts`; `evidence/TMDB-COMPLIANCE/footer-d1-*.png` | Low | None | **Compliant.** Wording approved by owner (D-1). The owner's visual check (NFR-004 §9 T1) is still pending. |
| C-2 | Use an approved TMDB logo (Terms §3; FAQ) | Official "Alt short (blue)" SVG in the footer | Commit `0de587f`; SHA-256 matches TMDB's filename hash; TC-052 | Low | None | **Compliant.** BUG-006 accepted by owner. |
| C-3 | Do not modify the logo's colour or aspect ratio, flip or rotate it (FAQ) | Footer renders it at `h-3 w-auto` with no filter or transform | Code review of `Footer.tsx`; not asserted by a test today | Low | Add style and aspect assertions (proposed TC-056 extends this to `/credits`) | **Compliant for the footer.** The test gap is closed in the D-2 CR. |
| C-4 | Logo less prominent than the app's mark (FAQ; Terms §3) | 12px TMDB logo vs 32px VH Movie icon plus wordmark | TC-052 | Low | Repeat on `/credits` (TC-056) | **Compliant (footer).** |
| C-5 | No implied endorsement; not misleading about the source (Terms §1.C, §3; FAQ) | Notice next to the logo; no partnership wording | NFR-004 audit 48/48 records | Low | Assert on `/credits` (AC-5, TC-054) | **Compliant (current pages).** |
| C-6 | Attribution in an "About"/"Credits" section (FAQ) | **Not implemented.** Footer only. | — | Medium: falls short of the FAQ guidance | Implement the `/credits` CR (AC-1–AC-9, TC-054–TC-057) | **Open.** CR reviewed, **awaiting owner approval** (OQ-FRD-010) |
| C-7 | Do not cache TMDB information > 6 months (Terms §1.C) | In-memory caches 2 min–24 h. **Watchlist snapshots (`movie_title`, `poster_path`, `release_year`) are kept with no time limit.** | `TMDB-DATA-RETENTION-PROPOSAL.md` §2; DB audit in `TMDB-RETENTION-REMEDIATION-PLAN.md` §2 | **High** for any item saved > 6 months (no real users yet) | R4: 30-day refresh / 150-day cleanup (retention migration at the next free version — `V5` is taken by the admin portal, PD-022 — job, tests TC-061–TC-065), subject to TMDB Q2/Q3 | **Open — non-compliant design.** Plan **awaiting owner approval** (OQ-FRD-011); TMDB answer pending |
| C-8 | Long-term storage of TMDB movie IDs in user records (Terms §1.C; not addressed explicitly) | `watchlist_items.tmdb_movie_id`, `reviews.tmdb_movie_id`, kept indefinitely | DB audit (plan §2) | Unknown until TMDB answers | Ask TMDB (letter Q1). If IDs are limited too, owner redesign decision. | **Open — awaiting TMDB clarification** |
| C-9 | Do not use TMDB as an image hosting service; no derivatives (Terms §1.C) | **TMDB images are downloaded, re-encoded to WebP, disk-cached (no size cap) and served from VH Movie's origin via `/_next/image`.** The endpoint also works as an open proxy for TMDB images. | Browser check on 2026-12-07 (`img src=/_next/image?url=https%3A%2F%2Fimage.tmdb.org...`); `next.config.ts` `remotePatterns` | **High** | R1: `TmdbImage` with `unoptimized`; remove `image.tmdb.org` from `remotePatterns`; TC-058–TC-060 | **Open — non-compliant implementation.** Plan **awaiting owner approval**; TMDB Q4 asked to confirm |
| C-10 | Backups and other copies within the 6-month limit (Terms §1.C, inferred) | No backups configured (nothing deployed) | — | Medium at deployment | Backup retention ≤ 150 days; run cleanup after restore (R5); TMDB Q5 | **Open — deployment-phase item** (not authorized yet) |
| C-11 | Logs contain no TMDB content beyond the minimum (data minimization) | Backend logs TMDB operation name and status only | `RestClientTmdbClient` log statements | Low | Platform log retention ≤ 6 months at deployment (R5) | **Compliant (code).** Retention is open for deployment. |
| C-12 | Purge all TMDB content on termination (Terms §1.D) | No runbook in the deployment docs yet | Runbook drafted (plan §6) | Medium | Add R6 to the deployment runbook; TMDB Q6 on IDs | **Open.** Runbook drafted, **awaiting owner approval** |
| C-13 | Commercial use only with a written agreement (Terms §2) | No revenue or AI features in code. Classified as a **non-commercial portfolio project, pending confirmation.** | Code search on 2026-12-07; BRD "portfolio application" | Medium: TMDB decides; "indirectly" is broad | Owner answers `TMDB-COMMERCIAL-USE-QUESTIONS.md` §3; send letter Q7; no revenue or AI features until resolved | **Open — awaiting owner answers and TMDB confirmation** (OQ-FRD-012) |
| C-14 | API key server-side only; never in client bundles (Terms, security) | Backend-only key; Next proxy | `bundle-secrets.test.ts`; TC-032; `VERIFY-2026-12-07-final-hardening.md` | Low | Keep the production security requirements | **Compliant** |
| C-15 | Use the API, not scraping (Terms; AGENTS.md) | `RestClientTmdbClient` REST API only | SPEC-002; code | Low | None | **Compliant** |

**Summary:**
- **Compliant (7):** C-1, C-2, C-3 (footer), C-4, C-5, C-14, C-15.
- **Partly compliant (1):** C-11 (code compliant; log retention open for deployment).
- **Open (7):** C-6, C-7, C-8, C-9, C-10, C-12, C-13.
- **High risk (2):** C-7 and C-9.

## 3. Owner decisions

| ID | Decision (2026-12-07) | Outcome | Status |
|----|-----------------------|---------|--------|
| D-1 | Adopt the API Terms §3 wording | Implemented (`CHORE-012`, `6873424`); OQ-FRD-009 resolved | Done |
| D-2 | Authorize a CR for `/credits` plus a footer link | CR reviewed (`CHORE-016`): AC-1–AC-9, TC-054–TC-057 | **Pending owner approval** |
| D-3 | Do not ignore the 6-month rule; audit, propose, seek clarification | Audit + proposal (`CHORE-014`); technical plan R1–R6 (`CHORE-016`); letter revision 2 ready | **Pending owner approval; letter to be sent by owner** |
| D-4 | Document the commercial-use restriction and questions; do not assume authorization | Questions + current/future feature classification (`CHORE-015`, `CHORE-016`) | **Pending owner answers** |

## 4. Correspondence log with TMDB

| Date | Channel | Topic | Status |
|------|---------|-------|--------|
| — | — | Clarification letter, revision 2 (Q1–Q8: IDs, snapshots, retention, images, backups, termination, commercial classification) | **Not sent.** The owner will send it from the API-key account. |

## 5. Pre-launch compliance gate (proposed)

Before any public launch:
- C-6 decided and implemented.
- C-7 and C-9 implemented, or confirmed in writing by TMDB.
- C-8, C-10 and C-12 resolved.
- C-13 answered.
- The sources in §1 re-checked.

This works alongside the production security requirements in `VERIFY-2026-12-07-final-hardening.md`.

## 6. Documents

| Document | Purpose |
|----------|---------|
| `CR-OQ-FRD-010-credits-page.md` | D-2 change request (revision 2, reviewed) |
| `TMDB-DATA-RETENTION-PROPOSAL.md` | D-3 audit and options |
| `TMDB-RETENTION-REMEDIATION-PLAN.md` | D-3 technical plan R1–R6 |
| `TMDB-CLARIFICATION-REQUEST-DRAFT.md` | Letter to TMDB (revision 2), for the owner to send |
| `TMDB-COMMERCIAL-USE-QUESTIONS.md` | D-4 restriction, classification, questions |
| `REVIEW-2026-12-07-tmdb-compliance-handoff.md` | CHORE-016 review report and handoff |

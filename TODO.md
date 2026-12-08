# TODO — Movie Website

> **Status:** Increment D (Admin Portal) complete and merged to `main` (2026-12-08). Increment E (Admin Movie Catalogue, BR-006): requirements approved 2026-12-08; `SPEC-007` drafted and **awaiting owner approval**. The amended FR-007–FR-011, FR-013, FR-018, FR-022, FR-025–FR-028 and NFR-006 are back to `Approved` until re-verified under SPEC-007. Open: CHORE-016 TMDB compliance decisions (D-2–D-4)
> **Last Updated:** 2026-12-08

## CRITICAL RULES

1. **KISS.** Only add approved scope or clearly necessary implementation details.
2. **DRY.** Extract common patterns; avoid copy-paste.
3. **Claim before you code.** Set Owner + `in-progress` and commit the claim alone first.
4. **Cite an ID in every commit.** FR-/BUG-/CHORE-###.
5. **Follow the SPEC gate.** Only implement approved SPECs.
6. **No unauthorized streaming.** This is a movie discovery/catalogue product, not a movie hosting service.
7. **Protect secrets.** Never commit `.env`, API keys, JWT secrets, or credentials.

## TASK BOARD

Status values: `ready` · `in-progress` · `handoff→<role>` · `blocked` · `done`. Move finished rows to DONE.md.

| ID | Task | Req IDs | Owner | Status | Claimed |
|----|------|---------|-------|--------|---------|
| CHORE-021 | Draft requirements for Admin Movie Catalogue Management (BR-006, PRD-012+, FR-030+, NFR-007, PD-027+, change requests; move compliance retention migration to V7). Docs only. Requirements approved 2026-12-08; **`SPEC-007`, openapi 1.2.0, ERD `V6`, TC-104–TC-139 drafted; awaiting owner approval of SPEC-007** (incl. A-1–A-6, Q-1) | BR-006 | architect (Claude) | in-progress | 2026-12-08 |
| CHORE-022 | Implement SPEC-007 backend: `V6`, `catalogue/**`, watchlist/review/audit/dashboard/moderation changes, TC-104–TC-127 | FR-030–FR-043, NFR-007; amended FR-007–FR-011, FR-013, FR-018, FR-022, FR-025–FR-028 | - | blocked (SPEC-007 approval) | - |
| CHORE-023 | Implement SPEC-007 frontend: `/admin/movies/**`, `/movies/custom/[id]`, home/search sections, watchlist/review `MovieRef`, TC-128–TC-138 (after CHORE-022) | FR-030–FR-043, NFR-006, NFR-007 | - | blocked (SPEC-007 approval, CHORE-022) | - |
| - | CHORE-016 handed off to owner: `docs/compliance/REVIEW-2026-12-07-tmdb-compliance-handoff.md` (Q-O1–Q-O9). D-2/D-3/D-4 pending owner approval (NFR-004 signed off 2026-12-08) | - | - | - | - |

## BLOCKED / OPEN QUESTIONS

- CHORE-021 Admin Movie Catalogue (Increment E): BR-006, PRD-012–PRD-015, FR-030–FR-043, NFR-007 and change requests OQ-BR-007, OQ-PRD-007, OQ-FRD-022–OQ-FRD-027 approved 2026-12-08; OQ-FRD-028–OQ-FRD-032 defaults approved. `SPEC-007` awaits owner approval, including architect choices A-1–A-6 and deployment risk Q-1 (Vercel 4.5 MB function body limit vs the 5 MB upload limit). CHORE-022/CHORE-023 blocked on it.
- CHORE-018 Admin Portal (Increment D): requirements and change requests approved 2026-12-08. `SPEC-006` approved 2026-12-08 (incl. A-1–A-5). Implemented in CHORE-019/CHORE-020; FR-005, FR-011, FR-013, FR-014 and NFR-002 re-verified under SPEC-006, and NFR-004/NFR-006 verified after owner sign-off (2026-12-08). Branch merged to `main`.
- NFR-004: owner signed off 2026-12-08 (`Verified`); D-1 wording adopted (`CHORE-012`).
- OQ-FRD-010: `/credits` CR awaiting owner approval (`docs/compliance/CR-OQ-FRD-010-credits-page.md`); not implemented.
- OQ-FRD-011: TMDB 6-month caching. Watchlist snapshots are unbounded and TMDB images are proxied/re-encoded via `/_next/image`. Owner to choose options and send the TMDB clarification (`docs/compliance/TMDB-DATA-RETENTION-PROPOSAL.md`).
- OQ-FRD-012: commercial use not confirmed; no revenue/AI features until resolved (`docs/compliance/TMDB-COMMERCIAL-USE-QUESTIONS.md`).

- Note: `docker-compose.yml` default port `5432` conflicts with an already-running local system PostgreSQL 18 daemon on this macOS host; Testcontainers provisions dedicated `postgres:16-alpine` containers cleanly on ephemeral ports.

> **Completed work:** DONE.md · **Lessons learned:** LESSONS_LEARNED.md · **Workflow:** docs/WORKFLOW.md

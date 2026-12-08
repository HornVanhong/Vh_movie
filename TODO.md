# TODO — Movie Website

> **Status:** Phase 8 & hardening verification complete (`FR-001`–`FR-015`, `NFR-001`–`NFR-003`, `NFR-005` Verified; `NFR-004` Approved); awaiting owner sign-off before next phase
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
| CHORE-018 | Admin Portal (Increment D): draft BR-005, PRD-007+, FR-016+, NFR-006, PD-015+ and change requests as Draft; move retention migration off `V5`. Docs only; no SPEC or code until owner approval | BR-005, PRD-007–PRD-011, FR-016–FR-029, NFR-006 | analyst (Claude) | handoff→owner (approve Drafts + answer OQ-FRD-013–OQ-FRD-021) | 2026-12-08 |
| - | CHORE-016 handed off to owner: `docs/compliance/REVIEW-2026-12-07-tmdb-compliance-handoff.md` (Q-O1–Q-O9). D-2/D-3/D-4 pending owner approval; NFR-004 owner sign-off pending | - | - | - | - |

## BLOCKED / OPEN QUESTIONS

- CHORE-018 Admin Portal (Increment D): Draft BR-005, PRD-007–PRD-011, FR-016–FR-029, NFR-006 await owner approval. Change requests OQ-BR-006, OQ-PRD-006, OQ-FRD-013–OQ-FRD-015; open questions OQ-FRD-016–OQ-FRD-021 (proposed defaults given). PD-026 `/help` needs confirmation. No SPEC or code until approved.
- NFR-004 owner final review: `BUG-001`–`BUG-007` fixed and agent-verified; D-1 wording adopted (`CHORE-012`). Owner checklist and sign-off pending.
- OQ-FRD-010: `/credits` CR awaiting owner approval (`docs/compliance/CR-OQ-FRD-010-credits-page.md`); not implemented.
- OQ-FRD-011: TMDB 6-month caching. Watchlist snapshots are unbounded and TMDB images are proxied/re-encoded via `/_next/image`. Owner to choose options and send the TMDB clarification (`docs/compliance/TMDB-DATA-RETENTION-PROPOSAL.md`).
- OQ-FRD-012: commercial use not confirmed; no revenue/AI features until resolved (`docs/compliance/TMDB-COMMERCIAL-USE-QUESTIONS.md`).

- Note: `docker-compose.yml` default port `5432` conflicts with an already-running local system PostgreSQL 18 daemon on this macOS host; Testcontainers provisions dedicated `postgres:16-alpine` containers cleanly on ephemeral ports.

> **Completed work:** DONE.md · **Lessons learned:** LESSONS_LEARNED.md · **Workflow:** docs/WORKFLOW.md

# TODO — Movie Website

> **Status:** Phase 7 complete (`CHORE-006` handed off to owner); awaiting review before Phase 8
> **Last Updated:** 2026-12-07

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
| CHORE-006 | Phase 7: Implement auth, HttpOnly cookies, refresh rotation, CSRF, and `/users/me` (`SPEC-003`) | FR-004, FR-005, FR-006, FR-014, FR-015, NFR-001, NFR-002 | AI developer | handoff→owner | 2026-12-07 |
| CHORE-007 | Phase 8A: Implement personal watchlist (`SPEC-004`) | FR-007, FR-008, FR-009, NFR-002, NFR-004 | - | blocked | - |
| CHORE-008 | Phase 8B: Implement public & owned movie reviews (`SPEC-005`) | FR-010, FR-011, FR-013, NFR-002, NFR-004 | - | blocked | - |

## BLOCKED / OPEN QUESTIONS

- `CHORE-007` and `CHORE-008` (Phase 8 watchlist and reviews) remain blocked until Phase 7 (`CHORE-006`) receives final owner authorization. (Note: `docker-compose.yml` default port `5432` conflicts with an already-running local system PostgreSQL 18 daemon on this macOS host; Testcontainers provisions dedicated `postgres:16-alpine` containers cleanly on ephemeral ports.)

> **Completed work:** DONE.md · **Lessons learned:** LESSONS_LEARNED.md · **Workflow:** docs/WORKFLOW.md

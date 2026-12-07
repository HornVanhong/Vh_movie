# TODO — Movie Website

> **Status:** Phase 8 & hardening verification complete (`FR-001`–`FR-015`, `NFR-001`–`NFR-003`, `NFR-005` Verified; `NFR-004` Approved); awaiting owner sign-off before next phase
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
| CHORE-012 | D-1: adopt TMDB API Terms attribution wording (footer + SPEC-001 + tests) | NFR-004 | claude-code (analyst/developer) | in-progress | 2026-12-07 |
| CHORE-013 | D-2: Credits page change request proposal (OQ-FRD-010; docs only, no code) | NFR-004 | claude-code (analyst/developer) | in-progress | 2026-12-07 |
| CHORE-014 | D-3: TMDB-derived persistent data audit, retention/refresh proposal, TMDB clarification draft (docs only) | NFR-003, NFR-004, FR-007, FR-008 | claude-code (analyst/developer) | in-progress | 2026-12-07 |
| CHORE-015 | D-4: document commercial-use restriction and confirmation questions (docs only) | NFR-004 | claude-code (analyst/developer) | in-progress | 2026-12-07 |

## BLOCKED / OPEN QUESTIONS

- NFR-004 owner final review: `BUG-001`–`BUG-007` fixed and agent-verified; owner checklist + sign-off pending. Owner decisions D-1 (notice wording), D-2 (About/Credits placement), D-3 (watchlist snapshot 6-month caching rule), D-4 (commercial use) are open in the report §10.

- Note: `docker-compose.yml` default port `5432` conflicts with an already-running local system PostgreSQL 18 daemon on this macOS host; Testcontainers provisions dedicated `postgres:16-alpine` containers cleanly on ephemeral ports.

> **Completed work:** DONE.md · **Lessons learned:** LESSONS_LEARNED.md · **Workflow:** docs/WORKFLOW.md

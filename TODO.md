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
| BUG-001 | Fix signed-in navbar overflow at 768px (F-1) | NFR-004 | claude-code (developer) | in-progress | 2026-12-07 |
| BUG-002 | Trap focus inside trailer dialog (F-2) | NFR-004 | claude-code (developer) | in-progress | 2026-12-07 |
| BUG-003 | Link/announce login & register field errors, focus first invalid (F-3) | NFR-004 | claude-code (developer) | in-progress | 2026-12-07 |
| BUG-004 | Star rating radio-group keyboard pattern (F-4) | NFR-004 | claude-code (developer) | in-progress | 2026-12-07 |
| BUG-005 | Escape closes mobile menu (F-5) | NFR-004 | claude-code (developer) | in-progress | 2026-12-07 |
| BUG-006 | Verify/correct official TMDB logo & attribution (F-6) | NFR-004 | claude-code (developer) | in-progress | 2026-12-07 |
| BUG-007 | Missing-poster accessible names on movie cards (F-7) | NFR-004 | claude-code (developer) | in-progress | 2026-12-07 |

## BLOCKED / OPEN QUESTIONS

- NFR-004 owner review: agent pre-check found F-1 (signed-in navbar overflows 33px at 768px) plus F-2–F-7; awaiting owner decision on which become `BUG-###` tasks. No fixes started.

- Note: `docker-compose.yml` default port `5432` conflicts with an already-running local system PostgreSQL 18 daemon on this macOS host; Testcontainers provisions dedicated `postgres:16-alpine` containers cleanly on ephemeral ports.

> **Completed work:** DONE.md · **Lessons learned:** LESSONS_LEARNED.md · **Workflow:** docs/WORKFLOW.md

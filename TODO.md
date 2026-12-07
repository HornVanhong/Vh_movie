# TODO — Movie Website

> **Status:** Phase 8 complete (`CHORE-007` & `CHORE-008` handed off to owner); awaiting review before Phase 9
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
| - | No active tasks claimed; awaiting Phase 8 owner review & next phase authorization | - | - | - | - |

## BLOCKED / OPEN QUESTIONS

- Note: `docker-compose.yml` default port `5432` conflicts with an already-running local system PostgreSQL 18 daemon on this macOS host; Testcontainers provisions dedicated `postgres:16-alpine` containers cleanly on ephemeral ports.

> **Completed work:** DONE.md · **Lessons learned:** LESSONS_LEARNED.md · **Workflow:** docs/WORKFLOW.md

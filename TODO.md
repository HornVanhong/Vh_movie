# TODO — Movie Website

> **Status:** Phase 4 complete (`CHORE-005` handed off for review) — ready for Phase 5 after approval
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
| CHORE-005 | Phase 4: Implement TMDB API adapter, caching, collections, search, genre discover, details, and WireMock tests (`SPEC-002`) | FR-001, FR-002, FR-003, FR-012, NFR-003, NFR-005 | owner | handoff→owner | 2026-12-07 |
| CHORE-009 | Phase 5–6: Implement Homepage, Discover, Search, and Movie Detail UI + Playwright E2E (`SPEC-002`) | FR-001, FR-002, FR-003, FR-012, NFR-004, NFR-005 | - | ready | - |
| CHORE-006 | Phase 7: Implement auth, HttpOnly cookies, refresh rotation, CSRF, and `/users/me` (`SPEC-003`) | FR-004, FR-005, FR-006, FR-014, FR-015, NFR-001, NFR-002 | - | ready | - |
| CHORE-007 | Phase 8A: Implement personal watchlist (`SPEC-004`) | FR-007, FR-008, FR-009, NFR-002, NFR-004 | - | blocked | - |
| CHORE-008 | Phase 8B: Implement public & owned movie reviews (`SPEC-005`) | FR-010, FR-011, FR-013, NFR-002, NFR-004 | - | blocked | - |

## BLOCKED / OPEN QUESTIONS

- Docker Desktop is not running locally; `TC-002` (`FlywayMigrationIT`) remains `Blocked` until Docker starts.
- `CHORE-009` (Phase 5–6 frontend movie UI) awaits owner review and approval of Phase 4 (`CHORE-005`).

> **Completed work:** DONE.md · **Lessons learned:** LESSONS_LEARNED.md · **Workflow:** docs/WORKFLOW.md

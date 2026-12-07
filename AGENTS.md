# AGENTS.md

Instructions for every AI coding agent and human working in this repository. This file is the shared project instruction source.

## Project Overview

**Project Name:** Movie Website

**Purpose:** Build a movie discovery platform where visitors can browse and search movie metadata, inspect movie details, and registered users can maintain watchlists and reviews.

**Product boundary:** This is a movie discovery/catalogue website, not a streaming-content hosting service. Do not implement unauthorized movie downloads, scraping of pirate sources, DRM circumvention, or video proxying.

### Architecture

- `frontend/`: Next.js App Router, React, TypeScript, Tailwind CSS.
- `backend/`: Java 21 and Spring Boot REST API.
- PostgreSQL stores application-owned data: users, roles, watchlist entries, reviews, and any explicitly approved cached/synchronized metadata.
- TMDB is an external movie metadata provider. Integrate through the backend unless a requirement explicitly approves a safe public client-side call. Keep API credentials server-side.
- Frontend communicates with backend through versioned JSON REST endpoints under `/api/v1`.
- Backend owns authentication, authorization, validation, business rules, and persistence.
- Docker Compose provides local PostgreSQL and application dependencies where appropriate.

### Key Integration Points

- Browser ↔ Next.js: pages, layouts, server/client components, accessible UI.
- Next.js ↔ Spring Boot: JSON REST API; define and document contracts before implementation.
- Spring Boot ↔ PostgreSQL: Spring Data JPA/Hibernate and database migrations.
- Spring Boot ↔ TMDB: server-side HTTP client, timeouts, error mapping, and rate-limit-aware behaviour.
- Authentication: Spring Security; use secure password hashing and carefully designed JWT handling. Never store plaintext passwords or expose signing secrets.

## Development Commands

Commands are intentionally not filled in until the AI agent creates the actual app structure and verifies the commands. Update this section only with commands that exist and have been run.

```bash
# Setup: see SETUP.md
# Backend unit tests (verified on JDK 25 targeting Java 21):
./backend/mvnw -f backend/pom.xml test
# Frontend typecheck, lint, build, Vitest, and Playwright E2E (verified on Node v24.16.0):
cd frontend && npm run typecheck && npm run lint && npm run build && npm run test && npm run test:e2e
# Guards:
python3 -m unittest discover -s .claude/hooks -p "test_*.py"
python3 .claude/hooks/trace_check.py
```

## Session Protocol

**Start**
1. Read `TODO.md`.
2. Read relevant entries in `LESSONS_LEARNED.md`.
3. Read the relevant requirements, SPEC, test cases, and traceability rows.
4. Claim one ready task before editing code.

**During**
- Follow `docs/WORKFLOW.md`.
- Work only on approved requirements and the files listed in the SPEC.
- Do not invent product decisions where requirements are unclear. Record an Open Question and stop that work.

**End**
1. Run relevant tests and `python .claude/hooks/trace_check.py`.
2. Update `TODO.md`.
3. Add a `DONE.md` entry.
4. Add a `LESSONS_LEARNED.md` entry for a non-obvious bug.
5. Hand off or release the task claim.

## Requirement Workflow

`BRD (BR-###) → PRD (PRD-###) → FRD (FR-### / NFR-###) → human approval → SPEC (SPEC-###) → TEST-PLAN (TC-###) → code + tests → VERIFY report`

The project owner is the human approver. Requirements currently in this repository are Draft. Do not implement them until they have been reviewed and approved.

## Requirement Rules

1. IDs use `BR-`, `PRD-`, `FR-`, `NFR-`, `SPEC-`, `TC-`, `BUG-`, and `CHORE-` followed by at least three digits. Never reuse IDs.
2. Every PRD links to a BR; every FR/NFR links to a PRD.
3. Every approved FR/NFR must have a SPEC and TC row in `docs/traceability.md`.
4. Requirements must be atomic and testable, with Given/When/Then acceptance criteria.
5. Never silently edit an Approved requirement. Add a Change Request and ask the human owner.
6. Commits cite a requirement or task ID.
7. Do not mark a requirement Verified without test evidence and a verification report.

## Multi-agent Protocol

Follow `docs/agents/ROLES.md`.
- Claim a ready TODO row and commit the claim alone.
- One owner per file set.
- Do not edit files claimed by another in-progress task.
- Hand off explicitly between roles.
- Escalate unclear requirements instead of guessing.
- Update traceability whenever requirements, specs, or tests are added.

## Security and Privacy Rules

- Never commit `.env`, API keys, JWT secrets, passwords, private keys, or production credentials.
- Keep `.env.example` limited to placeholder values.
- Validate and normalize user input on the backend.
- Enforce authorization on the backend; hiding a button is not authorization.
- Hash passwords using a Spring Security-supported adaptive password hash.
- Use parameterized database access through JPA; do not concatenate user input into SQL.
- Apply safe CORS, CSRF, cookie, and token-storage decisions in an approved security SPEC.
- Avoid logging passwords, tokens, API keys, or sensitive user data.
- Rate-limit authentication and other abuse-sensitive endpoints as specified.
- Do not trust ratings, review ownership, roles, or user IDs supplied by the browser.
- Treat TMDB data and external responses as untrusted input.
- Do not fetch arbitrary user-supplied URLs from the backend.

## TMDB and Content Rules

- Use TMDB only in accordance with its current API terms and attribution requirements.
- Never expose the TMDB API key in client-side bundles.
- Do not scrape TMDB pages as a substitute for its API.
- Do not imply that the site is endorsed by TMDB.
- Do not host or redistribute full movies or unauthorized streams.
- Review image licensing, attribution, caching, and commercial-use restrictions before launch.

## Critical Development Rules

- KISS: implement only approved scope.
- DRY: avoid duplicated logic and configuration.
- Prefer accessible, responsive UI and semantic HTML.
- Use DTOs at API boundaries; do not expose persistence entities directly.
- Add database migrations for schema changes; do not rely on automatic destructive schema updates.
- Handle loading, empty, error, and retry states in the UI.
- Add tests for behaviour, authorization, validation, and failure paths.
- Keep README and docs aligned with actual implemented behaviour.

## Definition of Done

- Linked automated tests pass.
- Relevant manual checks pass.
- `python .claude/hooks/trace_check.py` passes.
- A verification report exists in `docs/verify/`.
- Requirement status is updated only with evidence.
- `TODO.md` and `DONE.md` are updated.

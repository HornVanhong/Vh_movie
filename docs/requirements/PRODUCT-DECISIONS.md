# Product Decisions — Owner Review

Use this document to record decisions before the requirements are approved. The AI agent must not decide these silently.

| ID | Decision needed | Proposed default | Owner decision | Status |
|----|-----------------|-----------------|----------------|--------|
| PD-001 | Admin dashboard in MVP? | Defer until after MVP | Defer full admin dashboard until after MVP; keep backend role architecture ready for future admin features; no advanced moderation in MVP | Approved |
| PD-002 | Reviews in MVP? | Keep Should priority; defer if schedule is tight | Include in MVP (1–5 star scale, 1 review per user per movie, editable by owner, publicly readable, login required to submit) | Approved |
| PD-003 | Languages | English-first MVP | English only for MVP | Approved |
| PD-004 | Authentication | Email/password first; no social login initially | Email and password only for MVP | Approved |
| PD-005 | Movie provider | TMDB, subject to terms and attribution review | Approved: TMDB via server-side API key only, following TMDB attribution, API terms, and image usage rules | Approved |
| PD-006 | Metadata caching | Start with on-demand requests; decide permitted caching after terms review | Approved: short-TTL server-side caching + minimal watchlist display snapshots (subject to TMDB terms & attribution) | Approved |
| PD-007 | Trailer support | Link/embed only from legitimate sources; no video hosting | Approved: legitimate TMDB-provided trailer links/embeds only; no video hosting | Approved |
| PD-008 | Deployment | Choose provider and budget before production SPEC | Vercel (frontend) + Railway (Spring Boot + PostgreSQL); Docker Compose locally; keep deployment portable (Dockerfile/env-based) for future VPS migration | Approved |
| PD-009 | Review rating scale | Decide before review SPEC | 1–5 integer star rating scale | Approved |
| PD-010 | JWT/session strategy | Security SPEC must compare HttpOnly cookie/session options and CSRF implications | HttpOnly Secure cookies, short-lived JWT access tokens, DB-backed rotating refresh tokens, and CSRF protection | Approved |
| PD-011 | Genre browsing, filtering & sorting | Title search + collections in initial draft | Include browse-by-genre, filtering, and sorting in MVP alongside title search and curated homepage collections | Approved |
| PD-012 | Homepage collections | Subset or full standard TMDB lists | Include all four homepage collections: Trending, Popular, Top Rated, Upcoming | Approved |
| PD-013 | Review deletion | Confirm whether owners can delete own reviews | Approved: Review owners can both edit and delete their own reviews; backend enforces ownership | Approved |
| PD-014 | Cross-origin cookie & CSRF proxy | Next.js `/api/v1/*` proxy vs cross-site cookies | Approved: Next.js `/api/v1/*` proxy/rewrite to Railway; HttpOnly, Secure, SameSite=Lax cookies + CSRF protection; portable for VPS | Approved |

## Approval record

| Date | Decision | Approved by |
|------|----------|-------------|
| 2026-12-07 | PD-001 through PD-014 and BR-001–BR-004, PRD-001–PRD-006, FR-001–FR-015, NFR-001–NFR-005 approved for Phase 2 SPEC design | Human project owner |

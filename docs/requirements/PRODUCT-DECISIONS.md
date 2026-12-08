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
| PD-015 | Admin portal scope (lifts PD-001 deferral) | Admin tools deferred post-MVP | Lift the PD-001 deferral for Increment D. First release: dashboard counts, user management (status only), review moderation, read-only audit log viewer. Support ticket queue (`/admin/tickets`) deferred | Approved |
| PD-016 | Admin portal location | `/admin` in existing `frontend/` vs separate app | `/admin` route group inside the existing `frontend/` app (`app/(admin)/admin/...`); no separate deployment | Approved |
| PD-017 | First administrator provisioning | Startup promotion vs SQL runbook | On startup, promote an existing, already-registered account named by `ADMIN_BOOTSTRAP_EMAIL`. Idempotent and audit-logged. No password in config or migrations | Approved |
| PD-018 | Role management | Status only vs promote/demote | Status changes only (`ACTIVE` / `SUSPENDED`). No promote/demote endpoint or UI. Admins cannot suspend themselves | Approved |
| PD-019 | How fast suspension takes effect | Up to 15 min vs immediate | Immediate and site-wide: revoke all refresh tokens on suspension and re-check the user's stored status and role on every authenticated request. Change Request on FR-005, FR-014, NFR-002 (OQ-FRD-013) | Approved |
| PD-020 | Review moderation model | Soft-hide vs hard delete | Soft-hide and restore (reversible; row kept). Hidden reviews are excluded from public lists and averages (Change Request on FR-013, OQ-FRD-014). FR-010 one-review rule kept; the author still sees their own hidden review with a "Hidden by moderator" notice. Reason required (1–500 characters) and stored in the audit log. Suspending a user does not hide their reviews | Approved |
| PD-021 | Audit log | Contents, mutability, retention, visibility | Append-only (no update or delete). Stores reason and before/after status, with no PII beyond actor and target IDs. Kept indefinitely for MVP. Read-only viewer in `/admin` | Approved |
| PD-022 | Flyway migration numbering | Admin `V5` vs wait for retention `V5` | Admin work takes `V5`. The future TMDB retention migration uses the next available number (`docs/compliance/` updated by CHORE-018) | Approved |
| PD-023 | What administrators can see | Emails, TMDB data | Admins may see user emails in the admin user list and search; never password hashes or tokens. Review moderation shows `tmdbMovieId` and a link to `/movies/[id]`; no new TMDB titles are stored | Approved |
| PD-024 | Admin accessibility requirement | Amend NFR-004 vs new NFR | New `NFR-006` for the admin portal; `NFR-004` is not changed | Approved |
| PD-025 | Sequencing | Wait vs parallel | Run in parallel; do not wait for NFR-004 sign-off or OQ-FRD-010–OQ-FRD-012 | Approved |
| PD-026 | Public `/help` page | Defer vs static page now | Owner's answer kept an "optional" line: a static public `/help` FAQ and user guide page, with no support form or tickets. Confirmed 2026-12-08: static public `/help` page in Increment D (PRD-011 / FR-029, `Could`) | Approved |

## Approval record

| Date | Decision | Approved by |
|------|----------|-------------|
| 2026-12-07 | PD-001 through PD-014 and BR-001–BR-004, PRD-001–PRD-006, FR-001–FR-015, NFR-001–NFR-005 approved for Phase 2 SPEC design | Human project owner |
| 2026-12-08 | PD-015 through PD-025 (admin portal, Increment D) decided; PD-026 pending confirmation. Recorded by CHORE-018. The requirements they produce (BR-005, PRD-007–PRD-011, FR-016–FR-029, NFR-006) are Draft until approved | Human project owner |
| 2026-12-08 | PD-026 confirmed; OQ-FRD-016–OQ-FRD-020 proposed defaults approved; BR-005, PRD-007–PRD-011, FR-016–FR-029, NFR-006 and change requests OQ-BR-006, OQ-PRD-006, OQ-FRD-013–OQ-FRD-015 approved | Human project owner |

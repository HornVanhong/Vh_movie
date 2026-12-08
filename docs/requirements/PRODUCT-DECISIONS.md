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
| PD-027 | Flyway numbering for the movie catalogue | Catalogue `V6` vs retention `V6` | The admin movie catalogue takes `V6`. The planned TMDB retention migration in `docs/compliance/` moves to `V7` (expected; next free number at the time) | Approved |
| PD-028 | What "movies" admins manage | VH Movie entries only vs also hide/override TMDB movies | VH Movie's own catalogue entries only. TMDB movies stay read-only and cannot be edited, hidden or deleted by admins | Approved |
| PD-029 | Identity and public URL of a catalogue entry | Separate ID space vs share TMDB numeric IDs | Own ID space (UUID), never mixed with TMDB IDs; public detail route `/movies/custom/{id}` | Approved |
| PD-030 | Watchlists and reviews for catalogue entries | Not in this release vs supported | Supported for published entries, with the same rules as TMDB movies. Requires change requests on the watchlist and review requirements and SPEC-004/005/006 | Approved |
| PD-031 | Where published entries appear | Detail only / homepage / search / discover | Own detail page; a "From VH Movie" section on the homepage; a separate "From VH Movie" block above TMDB results in `/search`. Not in `/discover` for now; not interleaved into TMDB result pages | Approved |
| PD-032 | Artwork source and storage | Upload / URL / both; PostgreSQL / volume / object storage | File upload only (no image URLs, so no third-party hotlinking or host allowlist). Images stored in PostgreSQL | Approved |
| PD-033 | Upload rules and image rights | Proposed 6000×6000 px cap | JPEG, PNG or WebP only, verified by file signature (magic bytes); at most 5 MB; dimensions read from the file header **before** decoding and capped at **4096×4096 px** (owner adjustment, to avoid memory spikes during re-encoding); re-encoded on the server to strip metadata; served with `X-Content-Type-Options: nosniff`; no SVG. The admin must confirm the right to use each image; an optional credit line is stored and shown | Approved |
| PD-034 | Trailer source | YouTube only vs also Vimeo | YouTube only: the admin pastes a YouTube URL; the video key is extracted and validated and played with the existing privacy-enhanced (`youtube-nocookie.com`) embed. The backend never requests the URL | Approved |
| PD-035 | Fields and limits | — | Title required (1–300 chars); overview optional (≤ 2000); release date optional; runtime optional (1–999 min); genres 0–5; poster required to publish; backdrop and trailer optional. No cast, crew or age rating | Approved |
| PD-036 | Genre list | VH list / TMDB genre IDs / free text | Fixed VH Movie list with the same names as TMDB's 19 movie genres; TMDB genre IDs are not stored (avoids long-term TMDB ID storage, compliance C-8) | Approved |
| PD-037 | Status model and archived entries | — | `DRAFT` → `PUBLISHED` → `ARCHIVED`; an archived entry can be published again. Drafts and archived entries return `404` publicly. Watchlist items and reviews of an archived entry are kept but hidden, and reappear when it is published again | Approved |
| PD-038 | Delete | Archive only / archive + hard delete of drafts / hard delete any | Archive is the normal action. Permanent delete only for drafts that were never published | Approved |
| PD-039 | Dashboard counts | — | Add published, draft and archived catalogue entry counts to the admin overview (change request on FR-018) | Approved |
| PD-040 | Audit of catalogue actions | Reason for all vs some; what to record | Actions `MOVIE_CREATED`, `MOVIE_UPDATED`, `MOVIE_PUBLISHED`, `MOVIE_ARCHIVED`, `MOVIE_RESTORED`, `MOVIE_DELETED`, target type `MOVIE`, written in the same transaction through the append-only log. Reason required for publish, archive, restore and delete; optional for create and edit. Entries record status before/after and, for edits, the names of changed fields only — never field contents | Approved |
| PD-041 | Concurrent edits by two admins | — | Version-checked saves: a save based on an outdated version is refused with `409` and the admin is asked to reload | Approved |
| PD-042 | Accessibility and security requirements | — | Admin catalogue screens are covered by `NFR-006` through a change request; new `NFR-007` for upload and link security | Approved |
| PD-043 | Sequencing | — | Run in parallel with the open CHORE-016 compliance items. Catalogue entry pages carry an "Added by VH Movie" label so they are not mistaken for TMDB content; commercial use (OQ-FRD-012) remains unresolved | Approved |

## Approval record

| Date | Decision | Approved by |
|------|----------|-------------|
| 2026-12-07 | PD-001 through PD-014 and BR-001–BR-004, PRD-001–PRD-006, FR-001–FR-015, NFR-001–NFR-005 approved for Phase 2 SPEC design | Human project owner |
| 2026-12-08 | PD-015 through PD-025 (admin portal, Increment D) decided; PD-026 pending confirmation. Recorded by CHORE-018. The requirements they produce (BR-005, PRD-007–PRD-011, FR-016–FR-029, NFR-006) are Draft until approved | Human project owner |
| 2026-12-08 | PD-026 confirmed; OQ-FRD-016–OQ-FRD-020 proposed defaults approved; BR-005, PRD-007–PRD-011, FR-016–FR-029, NFR-006 and change requests OQ-BR-006, OQ-PRD-006, OQ-FRD-013–OQ-FRD-015 approved | Human project owner |
| 2026-12-08 | PD-027 through PD-043 (admin movie catalogue, Increment E) decided: all proposed defaults accepted, with the upload dimension cap changed to 4096×4096 px read before decoding. Recorded by CHORE-021. The requirements they produce (BR-006, PRD-012–PRD-015, FR-030–FR-043, NFR-007) and change requests are Draft until approved | Human project owner |
| 2026-12-08 | BR-006, PRD-012–PRD-015, FR-030–FR-043, NFR-007 and change requests OQ-BR-007, OQ-PRD-007, OQ-FRD-022–OQ-FRD-027 approved; OQ-FRD-028–OQ-FRD-032 proposed defaults approved | Human project owner |

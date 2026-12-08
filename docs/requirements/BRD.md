# Business Requirements Document (BRD)

> **Project:** Movie Website
> **Owner:** Human project owner
> **Status:** Approved
> **Last Updated:** 2026-12-07

Answers why the project is being built. These requirements are proposals for owner review, not approved commitments.

## 1. Background & Problem

People who enjoy movies need one place to discover titles, search movie information, inspect details, and keep a personal list of movies they want to watch. This project will provide a movie discovery website as a full-stack portfolio application.

The project also provides practical experience with a modern TypeScript frontend, a Java/Spring backend, relational database design, external API integration, authentication, testing, and deployment.

## 2. Objectives & Success Metrics

| ID | Objective | Metric | Target | Deadline |
|----|-----------|--------|--------|----------|
| BR-001 | Provide a usable movie discovery experience | Core public discovery journeys pass their acceptance tests | All approved Must-priority journeys pass | Before MVP release |
| BR-002 | Allow users to keep personal movie lists and reviews | Authenticated watchlist and review test cases pass | All approved Must-priority cases pass | Before MVP release |
| BR-003 | Demonstrate a maintainable full-stack architecture | Backend, frontend, database, and API documentation are present | All approved architecture deliverables reviewed | Before portfolio release |
| BR-004 | Demonstrate reliable and secure application behaviour | Automated tests and security acceptance checks pass | All release-blocking tests pass | Before portfolio release |
| BR-005 | Let authorized administrators keep user accounts and user-generated reviews under control, with every administrative action accountable | Admin access, user status, review moderation, and audit log test cases pass | All approved Must-priority admin cases pass; 100% of admin state changes produce an audit entry | Increment D (date set by owner) |
| BR-006 | Let authorized administrators maintain VH Movie's own movie catalogue entries (metadata, artwork, trailer link, publication status) alongside TMDB data, with every change accountable and without hosting any movie video | Admin movie catalogue, public display, and artwork-security test cases pass | All approved Must-priority catalogue cases pass; 100% of catalogue state changes produce an audit entry; 0 accepted uploads outside the approved image rules | Increment E (date set by owner) |

## 3. Stakeholders

| Role | Name | Interest / Responsibility |
|------|------|---------------------------|
| Product owner | Human project owner | Approves scope, requirements, priorities, and changes |
| End user | Website visitor | Discovers and searches movies |
| Registered user | Website account holder | Manages watchlist and reviews |
| Administrator | Authorized site operator | Manages application-level moderation/configuration if approved |
| AI coding agent | Assigned AI tool | Drafts specs, implements approved tasks, tests, and documents work |

## 4. Scope

**In scope (MVP):**
- Public home/discovery page with curated movie collections (Trending, Popular, Top Rated, Upcoming).
- Browse by genre, filter, sort, and search movie metadata by title.
- Movie detail page with metadata, genres, ratings, available cast information, and legitimate trailer embeds.
- User registration, email/password login, session refresh, and logout.
- Personal watchlist with minimal display snapshots.
- Publicly readable user-submitted movie ratings (1–5 stars) and reviews (one per user per movie, editable by owner).
- Responsive dark-themed layout and accessible interactions (English-only MVP).
- Backend REST API with future-ready role support, PostgreSQL persistence, server-side TMDB integration with short-TTL caching and attribution.
- Automated tests and portable Docker/Railway/Vercel deployment documentation.

**Potential later scope (deferred post-MVP):**
- Advanced moderation workflows (reporting, appeals) and support tickets. *(Admin dashboard moved to Increment D by OQ-BR-006.)*
- Personalized recommendations.
- Social sharing, OAuth login, and public user profiles.
- Localization and multiple languages.

**Increment D — Admin Operations (approved 2026-12-08, PD-015, BR-005):**
- Admin portal: dashboard summary counts, user account status management, review moderation (hide/restore), read-only audit log.
- Static public help page (PD-026).
- Still deferred: support ticket queue, role promote/demote, advanced moderation workflows (reporting, appeals).

**Increment E — Admin Movie Catalogue (approved 2026-12-08, PD-027–PD-043, BR-006):**
- Administrators create, list/search, edit, publish, archive, restore, and delete never-published draft VH Movie catalogue entries: title, overview, release date, runtime, genres, uploaded poster/backdrop artwork, optional YouTube trailer link.
- Published entries appear on their own detail page, in a "From VH Movie" homepage section and search block, and can be saved to watchlists and reviewed.
- TMDB movies stay read-only. Only still artwork images are uploaded, never video; the *Out of scope* exclusion of full-movie hosting, uploading, and streaming still applies.

**Out of scope:**
- Hosting, uploading, downloading, or streaming full copyrighted movies.
- Scraping unauthorized streaming sites or linking to piracy sources.
- Paid subscriptions, payment processing, and advertising.
- Native mobile applications.
- Real-time chat or social networking.
- Claiming endorsement by TMDB.

## 5. Constraints & Assumptions

- **Budget / time:** Portfolio project; hosting and external API costs should be minimized. The owner will decide the release timeline.
- **Regulatory / compliance:** Follow applicable privacy and consumer rules. Review TMDB API terms, attribution, image usage, caching, and commercial-use conditions before release.
- **Technical:** Intended stack is Next.js + TypeScript, Spring Boot + Java 21, PostgreSQL, and TMDB API.
- **Assumptions:** TMDB provides the movie metadata needed for the MVP. Application-owned user data is stored in PostgreSQL. No movie playback service is required.
- **Assumptions:** The first release is English-first unless the owner approves localization.
- **Assumptions:** A single deployment environment is sufficient for the first portfolio release.
- **Assumptions:** Admin-created catalogue entries and their artwork are application-owned data; administrators confirm they have the rights to each uploaded image (PD-033).

## 6. Risks

| Risk | Likelihood | Impact | Mitigation |
|------|-----------|--------|------------|
| TMDB API limits or outage | Medium | Medium | Handle timeouts/errors, cache permitted data, and provide graceful empty/error states |
| TMDB terms or image usage misunderstood | Medium | High | Review current official terms and attribution requirements before release |
| Authentication implementation has security flaws | Medium | High | Use Spring Security, password hashing, authorization tests, and security review |
| Scope expands beyond portfolio MVP | High | Medium | Keep Must/Should/Could priorities and approve changes explicitly |
| External API response changes | Medium | Medium | Isolate TMDB mapping in backend integration layer and test error/contract handling |
| AI-generated code is incorrect or insecure | Medium | High | Require specs, human review, tests, and verification evidence |

## 7. Open Questions / Change Requests

- [x] OQ-BR-001: Confirm whether an admin dashboard is required in the first release or deferred. *(Resolved: Deferred post-MVP; keep architecture ready for future roles.)*
- [x] OQ-BR-002: Confirm whether user reviews are required in MVP or watchlists alone are sufficient. *(Resolved: Included in MVP with 1–5 star scale, 1 review per user per movie, editable by owner, publicly readable.)*
- [x] OQ-BR-003: Confirm whether the site is English-only for MVP or must support Khmer and English. *(Resolved: English-only for MVP.)*
- [x] OQ-BR-004: Confirm hosting provider and budget before deployment design. *(Resolved: Vercel frontend + Railway backend/PostgreSQL + Docker Compose locally; portable config.)*
- [x] OQ-BR-005: Confirm whether TMDB integration is acceptable for the intended portfolio/public usage after reviewing its current terms. *(Resolved: Approved for portfolio/discovery usage with server-side API key, short-TTL caching, and required TMDB attribution; verify final attribution placement during implementation.)*

- [x] OQ-BR-006 (`CHORE-018`, change request): Move "Admin dashboard and advanced moderation workflows" from *Potential later scope* into Increment D as limited by PD-015 (dashboard counts, user status, review hide/restore, read-only audit log). On approval, the *Potential later scope* bullet becomes "Advanced moderation workflows (reporting, appeals) and support tickets". Also resolves OQ-BR-001's deferral for this increment only. *(Approved 2026-12-08; applied to §4.)*

- [x] OQ-BR-007 (`CHORE-021`, change request, PD-028): Add to §4 a new block **"Increment E — Admin Movie Catalogue (BR-006)"**: administrators create, list/search, edit, publish, archive, restore, and delete never-published draft VH Movie catalogue entries (title, overview, release date, runtime, genres, uploaded poster/backdrop artwork, optional YouTube trailer link); published entries appear on their own detail page, in a "From VH Movie" homepage section and search block, and can be saved to watchlists and reviewed. TMDB movies stay read-only. The *Out of scope* bullet "Hosting, uploading, downloading, or streaming full copyrighted movies" is unchanged and still applies: only still artwork images are uploaded, never video. §5 *Assumptions* gains: "Admin-created catalogue entries and their artwork are application-owned data; administrators confirm they have the rights to each uploaded image (PD-033)." *(Approved 2026-12-08; applied to §4 and §5.)*

## 8. Change Log

| Date | ID | Change | Approved by |
|------|----|--------|-------------|
| 2026-12-07 | BR-001–BR-004 | Initial draft for Movie Website | Pending |
| 2026-12-07 | BR-001–BR-004 | Approved by owner for Phase 2 SPEC design | Human project owner |
| 2026-12-08 | BR-005, OQ-BR-006 | Drafted Admin Operations objective and Increment D scope (`CHORE-018`, PD-015) | Pending |
| 2026-12-08 | BR-005, OQ-BR-006 | BR-005 approved; §4 scope updated per OQ-BR-006 | Human project owner |
| 2026-12-08 | BR-006, OQ-BR-007 | Drafted admin movie catalogue objective and §4/§5 change request (`CHORE-021`, PD-027–PD-043) | Pending |
| 2026-12-08 | BR-006, OQ-BR-007 | BR-006 approved; §4 Increment E block and §5 assumption added per OQ-BR-007 | Human project owner |

# Product Requirements Document (PRD)

> **Project:** Movie Website
> **Owner:** Human project owner
> **Status:** Approved
> **Last Updated:** 2026-12-07

Answers what the user gets. Each item links to a BR in `BRD.md`.

## 1. Personas

| Persona | Goal | Pain today |
|---------|------|-----------|
| Visitor | Discover and search movie titles | Movie information is spread across multiple sites |
| Registered user | Save movies and manage personal reviews | No personal list within this application |
| Administrator | Keep accounts and reviews under control; maintain VH Movie's own catalogue entries; trace every admin action | No admin interface before Increment D |

## 2. Product Requirements / User Stories

### PRD-001: Discover movies
- **Links:** BR-001, BR-003
- **Story:** As a visitor, I want to browse Trending, Popular, Top Rated, and Upcoming movie collections so that I can discover titles.
- **Priority:** Must
- **Acceptance (high level):**
  - The home page displays Trending, Popular, Top Rated, and Upcoming movie collections.
  - Each movie card shows available poster artwork, title, and release year/rating when available.
  - Loading, empty, and error states are displayed.
- **Status:** Approved

### PRD-002: Search, filter, and browse movie catalogue
- **Links:** BR-001, BR-003
- **Story:** As a visitor, I want to search movies by title, browse by genre, and filter or sort results so that I can find titles that match my interests.
- **Priority:** Must
- **Acceptance (high level):**
  - A visitor can submit a movie title search query.
  - A visitor can browse movies by genre and apply supported filter and sort options.
  - Search and browse results can be opened to view movie details.
  - No-result and provider-error states are clear.
- **Status:** Approved

### PRD-003: View movie details
- **Links:** BR-001, BR-003
- **Story:** As a visitor, I want to view a movie's information so that I can decide whether it interests me.
- **Priority:** Must
- **Acceptance (high level):**
  - Detail page shows available title, overview, poster/backdrop, release date, genres, runtime, and provider rating.
  - Missing metadata is handled without breaking the page.
  - Cast and legitimate trailer link/embed information appear when available and permitted.
- **Status:** Approved

### PRD-004: Manage an account
- **Links:** BR-002, BR-004
- **Story:** As a visitor, I want to register and sign in with email and password so that I can use personal features.
- **Priority:** Must
- **Acceptance (high level):**
  - A user can register with email, display name, and password, and sign in.
  - Invalid credentials and duplicate email details are handled safely.
  - Protected features require authentication via secure HttpOnly cookie sessions with refresh rotation.
- **Status:** Approved

### PRD-005: Maintain a personal watchlist
- **Links:** BR-002, BR-003
- **Story:** As a registered user, I want to add and remove movies from my watchlist so that I can remember what I plan to watch.
- **Priority:** Must
- **Acceptance (high level):**
  - An authenticated user can add a movie to their own watchlist.
  - The same movie cannot appear twice in the same user's watchlist.
  - A user cannot read or modify another user's watchlist.
- **Status:** Approved

### PRD-006: Submit, view, and manage movie reviews
- **Links:** BR-002, BR-004
- **Story:** As a visitor or registered user, I want to read public movie reviews and (when signed in) submit and manage my own 1–5 star review so that opinions are shared.
- **Priority:** Must
- **Acceptance (high level):**
  - Any visitor can read public movie reviews that are not hidden by a moderator, and an aggregate local rating of those reviews, on movie detail pages. *(Amended by OQ-PRD-006.)*
  - An authenticated user can submit one 1–5 star rating and optional written review per movie.
  - A user can edit (and delete) only their own review; a user cannot modify another user's review.
- **Status:** Approved

### PRD-007: Access the admin portal and its overview
- **Links:** BR-005, BR-004
- **Story:** As an administrator, I want a protected admin area that opens on summary counts of users, reviews, and watchlists so that I can see the state of the service at a glance.
- **Priority:** Must
- **Acceptance (high level):**
  - Only an active administrator can open the admin area or call its API; visitors and regular users are refused without seeing admin data.
  - The overview shows counts of users (total, active, suspended, admins), reviews (total, visible, hidden), watchlist items, and VH Movie catalogue entries (published, draft, archived), using application-owned data only. *(Amended by OQ-PRD-007.)*
  - The first administrator is created by promoting an existing registered account named in deployment configuration, never through a stored password.
- **Status:** Approved

### PRD-008: Manage user account status
- **Links:** BR-005, BR-004
- **Story:** As an administrator, I want to find user accounts and suspend or reactivate them so that abusive accounts lose access immediately.
- **Priority:** Must
- **Acceptance (high level):**
  - An administrator can search users by email or display name and filter by status and role, page by page.
  - An administrator can suspend or reactivate another user with a required reason; they cannot change their own status.
  - A suspended user loses access on their next request and cannot sign in or refresh a session until reactivated.
  - Password hashes and tokens are never shown.
- **Status:** Approved

### PRD-009: Moderate user reviews
- **Links:** BR-005, BR-002
- **Story:** As an administrator, I want to hide or restore reviews that break the content policy so that public review pages stay appropriate without losing the original record.
- **Priority:** Must
- **Acceptance (high level):**
  - An administrator can list reviews, filtered by visibility and movie, with a link to each movie's page.
  - An administrator can hide a visible review or restore a hidden one, giving a required reason.
  - Hidden reviews do not appear in public review lists or rating averages; the author still sees their own hidden review with a "Hidden by moderator" notice.
- **Status:** Approved

### PRD-010: Review the admin audit trail
- **Links:** BR-005, BR-004
- **Story:** As an administrator, I want a read-only log of every administrative action so that each change can be traced to who made it, when, and why.
- **Priority:** Must
- **Acceptance (high level):**
  - Every admin state change (suspend, reactivate, hide, restore, bootstrap promotion, and catalogue create, edit, publish, archive, restore, delete) records who, what, which target, and when; why is required for every change except catalogue create and edit; the before/after status, and for catalogue edits the names of the changed fields. *(Amended by OQ-PRD-007.)*
  - The log cannot be edited or deleted through the application and is kept indefinitely for MVP.
  - Administrators can browse and filter the log in the admin area.
- **Status:** Approved

### PRD-011: Read a public help page
- **Links:** BR-001
- **Story:** As a visitor, I want a help page that answers common questions about accounts, watchlists, reviews, and where movie data comes from so that I can use the site without contacting anyone.
- **Priority:** Could
- **Acceptance (high level):**
  - A static help page is reachable by anyone from the site footer.
  - It has no contact form and collects no data.
- **Status:** Approved

### PRD-012: Manage VH Movie catalogue entries
- **Links:** BR-006, BR-004
- **Story:** As an administrator, I want to add, find, and edit VH Movie's own movie entries, including poster and backdrop artwork and an optional trailer link, so that the site can feature titles that are not driven by TMDB.
- **Priority:** Must
- **Acceptance (high level):**
  - An administrator can create an entry with a title, overview, release date, runtime, and genres; it starts as a draft that the public cannot see.
  - An administrator can list entries page by page, search them by title, and filter them by status.
  - An administrator can edit any entry; if another administrator saved a change in the meantime, the edit is refused instead of overwriting it.
  - An administrator can upload a poster and a backdrop image (JPEG, PNG, or WebP, at most 5 MB and 4096×4096 px) after confirming the right to use it, with an optional credit line. Images are cleaned of hidden metadata.
  - An administrator can attach one YouTube trailer link; no other video source and no video file is accepted.
  - TMDB movies cannot be edited, hidden, or deleted from here.
- **Status:** Approved

### PRD-013: Control the lifecycle of a catalogue entry
- **Links:** BR-006, BR-004
- **Story:** As an administrator, I want to publish, archive, and restore catalogue entries, and delete drafts that were never published, so that only finished entries are public and past entries can be withdrawn without losing their history.
- **Priority:** Must
- **Acceptance (high level):**
  - A draft with a title and poster can be published; a published entry can be archived; an archived entry can be published again. Each of these needs a reason.
  - A draft that was never published can be permanently deleted after a confirmation and a reason; any other entry can only be archived.
  - Archived entries disappear from the public site; their saved watchlist items and reviews are kept and come back if the entry is published again.
  - Every create, edit, publish, archive, restore, and delete appears in the audit log with who, when, why (where required), the status before and after, and the names of the fields that changed.
  - The admin overview shows how many entries are published, draft, and archived.
- **Status:** Approved

### PRD-014: Discover VH Movie catalogue entries on the public site
- **Links:** BR-006, BR-001
- **Story:** As a visitor, I want to find and open VH Movie's own published entries next to TMDB movies so that I can discover titles featured by the site.
- **Priority:** Must
- **Acceptance (high level):**
  - Each published entry has its own detail page with its artwork, details, and trailer, labelled "Added by VH Movie" so it is not mistaken for TMDB data.
  - The home page shows a "From VH Movie" section of published entries when there are any.
  - A title search also shows matching published entries in a separate "From VH Movie" block above the TMDB results.
  - Drafts and archived entries are never shown to visitors.
- **Status:** Approved

### PRD-015: Save and review VH Movie catalogue entries
- **Links:** BR-006, BR-002
- **Story:** As a registered user, I want to add published VH Movie entries to my watchlist and review them like any other movie so that the site works the same for every title.
- **Priority:** Must
- **Acceptance (high level):**
  - A signed-in user can add a published entry to their watchlist and remove it, with the same one-per-movie rule as TMDB movies.
  - A signed-in user can rate and review a published entry with the same rules, moderation, and "Hidden by moderator" behaviour as TMDB movies.
  - While an entry is archived, it is left out of watchlists and its reviews are not shown; nothing is deleted.
- **Status:** Approved

## 3. User Flows

### Public discovery
1. Visitor opens the home page.
2. Website loads approved movie collections.
3. Visitor browses or searches.
4. Visitor opens a movie detail page.
5. Website displays available metadata and related information.

### Registration and login
1. Visitor opens registration.
2. Visitor submits valid account details.
3. Backend validates input and creates the account with a securely hashed password.
4. User signs in.
5. Backend issues an authenticated session/token according to the approved security design.
6. User can access protected features.

### Watchlist
1. Signed-in user opens a movie.
2. User selects Add to Watchlist.
3. Backend verifies identity and persists the association.
4. User opens their watchlist and sees the saved movie.
5. User removes the movie; it no longer appears in the list.

### Review (MVP)
1. Visitor opens a movie detail page and reads public reviews.
2. Signed-in user submits a 1–5 star rating and optional review text (one review per user per movie).
3. Backend validates and stores the review.
4. Signed-in user can edit or delete only their own review.

### Admin (PRD-007 to PRD-010)
1. Administrator signs in and opens the admin area.
2. Backend confirms the account is an active administrator; anyone else is refused.
3. Administrator reviews the overview counts.
4. Administrator finds a user or review, chooses suspend/reactivate or hide/restore, and enters a reason.
5. Backend applies the change and records an audit entry together.
6. Administrator can see the change in the audit log.

## 4. Release Plan

| Release | PRD items | Target date |
|---------|-----------|-------------|
| MVP | PRD-001 through PRD-006 (discovery, genre browse/filter/sort, search, details, auth, watchlist, reviews) | To be decided |
| Increment D | PRD-007 through PRD-011 (admin portal: overview, user status, review moderation, audit log; public help page) | To be decided |
| Increment E | PRD-012 through PRD-015 (admin movie catalogue; public display, watchlist and reviews of catalogue entries) | To be decided |
| Follow-up | Advanced moderation workflows (reporting, appeals), support tickets, plus approved enhancements | Post-MVP |

## 5. Non-Goals

- Hosting or delivering full-length movies.
- Piracy links, unauthorized downloads, or bypassing access controls.
- Payment/subscription processing.
- Native mobile apps.
- Social messaging.
- Personalized machine-learning recommendations in the MVP.

## 6. Open Questions / Change Requests

- [x] OQ-PRD-001: Should reviews be included in MVP or moved to the follow-up release? *(Resolved: Included in MVP.)*
- [x] OQ-PRD-002: Should users sign in using email/password only, or should OAuth providers be supported? *(Resolved: Email/password only for MVP.)*
- [x] OQ-PRD-003: Which collections should appear on the homepage: trending, popular, top-rated, upcoming, or a selected subset? *(Resolved: All four — Trending, Popular, Top Rated, Upcoming.)*
- [x] OQ-PRD-004: Should visitors be able to view public reviews without signing in? *(Resolved: Yes, publicly readable; login required to submit.)*
- [x] OQ-PRD-005: Is an admin dashboard needed for MVP? *(Resolved: Deferred post-MVP; keep architecture ready for future admin role.)*

- [x] OQ-PRD-006 (`CHORE-018`, change request): PRD-006 acceptance "Any visitor can read public movie reviews and aggregate local rating" would read "…public movie reviews that are not hidden by a moderator, and an aggregate rating of those reviews" (PD-020). Also update the *Administrator (proposed later)* persona to *Administrator* and add an Increment D row (PRD-007–PRD-011) to the Release Plan. *(Approved 2026-12-08; applied.)*

- [x] OQ-PRD-007 (`CHORE-021`, change request, PD-028–PD-043): On approval of PRD-012–PRD-015:
  - **PRD-007** acceptance "The overview shows counts of users (…), reviews (…), and watchlist items" adds "and VH Movie catalogue entries (published, draft, archived)" (PD-039).
  - **PRD-010** acceptance "Every admin state change (suspend, reactivate, hide, restore, bootstrap promotion) records who, what, which target, when, why, and the before/after status" becomes "Every admin state change (suspend, reactivate, hide, restore, bootstrap promotion, and catalogue create, edit, publish, archive, restore, delete) records who, what, which target, and when; why is required for every change except catalogue create and edit; the before/after status, and for catalogue edits the names of the changed fields" (PD-040).
  - **PRD-005** and **PRD-006**: no text change; their "a movie" also covers published VH Movie entries (PRD-015, PD-030).
  - **§1 Personas**: Administrator goal adds "maintain VH Movie's own catalogue entries".
  - **§4 Release Plan**: add row "Increment E | PRD-012 through PRD-015 (admin movie catalogue; public display, watchlist and reviews of catalogue entries) | To be decided".
  *(Approved 2026-12-08; applied.)*

## 7. Change Log

| Date | ID | Change | Approved by |
|------|----|--------|-------------|
| 2026-12-07 | PRD-001–PRD-006 | Initial product stories | Pending |
| 2026-12-07 | PRD-001–PRD-006 | Approved by owner for Phase 2 SPEC design | Human project owner |
| 2026-12-08 | PRD-007–PRD-011, OQ-PRD-006 | Drafted admin portal stories, public help page, and PRD-006 change request (`CHORE-018`) | Pending |
| 2026-12-08 | PRD-007–PRD-011, PRD-006 | PRD-007–PRD-011 approved; PRD-006 acceptance, Administrator persona and Release Plan updated per OQ-PRD-006 | Human project owner |
| 2026-12-08 | PRD-012–PRD-015, OQ-PRD-007 | Drafted admin movie catalogue stories and change request on PRD-007, PRD-010, personas and Release Plan (`CHORE-021`) | Pending |
| 2026-12-08 | PRD-012–PRD-015, PRD-007, PRD-010 | PRD-012–PRD-015 approved; PRD-007, PRD-010 acceptance, Administrator persona and Release Plan updated per OQ-PRD-007 | Human project owner |

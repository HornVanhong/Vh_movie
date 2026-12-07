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
| Administrator (proposed later) | Moderate user-generated content | No moderation interface until approved |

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
  - Any visitor can read public movie reviews and aggregate local rating on movie detail pages.
  - An authenticated user can submit one 1–5 star rating and optional written review per movie.
  - A user can edit (and delete) only their own review; a user cannot modify another user's review.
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

## 4. Release Plan

| Release | PRD items | Target date |
|---------|-----------|-------------|
| MVP | PRD-001 through PRD-006 (discovery, genre browse/filter/sort, search, details, auth, watchlist, reviews) | To be decided |
| Follow-up | Admin dashboard & moderation workflows, plus approved enhancements | Post-MVP |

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

## 7. Change Log

| Date | ID | Change | Approved by |
|------|----|--------|-------------|
| 2026-12-07 | PRD-001–PRD-006 | Initial product stories | Pending |
| 2026-12-07 | PRD-001–PRD-006 | Approved by owner for Phase 2 SPEC design | Human project owner |

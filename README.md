# Movie Website

A movie discovery and watchlist web application for users to browse movie information, search titles, view details, save watchlists, and write reviews.

## Project status

Requirements are prepared as **Draft**. The human project owner must review and approve them before AI agents create technical specifications or implement features.

## Planned technology

- Frontend: Next.js App Router, React, TypeScript, Tailwind CSS
- Backend: Java 21, Spring Boot 3, Spring Security, Spring Data JPA
- Database: PostgreSQL
- Movie metadata: The Movie Database (TMDB) API
- API style: REST, JSON
- Authentication: Spring Security with JWT
- Frontend tests: Vitest and Playwright
- Backend tests: JUnit 5, Spring Boot Test, Testcontainers
- Local environment: Docker Compose

Exact dependency versions and commands must be selected and verified during implementation. Do not claim a command or version was tested unless it was actually run.

## Product scope

The initial release is a movie discovery and information platform. It is **not** a video streaming service and does not host, download, proxy, or redistribute copyrighted movies. Trailer playback, if included, must use a legitimate TMDB-provided or rights-holder-provided embed/link and comply with its terms.

## Requirements

See `docs/requirements/BRD.md`, `PRD.md`, and `FRD.md`. All are Draft until approved by the project owner.

## Start with an AI coding agent

1. Open this folder as the project workspace.
2. Ask the AI agent to read `AGENTS.md`, `TODO.md`, `docs/WORKFLOW.md`, and the requirements.
3. Use the prompt in `AI_IMPLEMENTATION_PROMPT.md`.
4. Review and approve the Draft requirements before asking the agent to implement features.
5. Work one approved SPEC/task at a time. Require tests and a verification report.

## Project workflow

`BRD → PRD → FRD → human approval → SPEC → test cases → implementation → verification`

See `AGENTS.md` and `docs/WORKFLOW.md`.

## External service

TMDB is the planned source for movie metadata and artwork. A TMDB API key must be stored on the server and must never be exposed in browser code or committed to Git. Review TMDB's current API terms, attribution requirements, image usage rules, and commercial-use restrictions before release.

## License

Project source license and third-party asset/API permissions must be decided by the project owner before public release.

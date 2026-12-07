# Implementation Roadmap

This roadmap is a sequencing proposal. It does not authorize implementation while requirements remain Draft.

| Order | Workstream | Depends on | Expected outcome |
|------:|------------|------------|------------------|
| 0 | Owner review | Starter package | Approved BRD/PRD/FRD and answered open questions |
| 1 | Architecture and contracts | 0 | SPECs, API contract, data model, test cases |
| 2 | Repository bootstrap | 1 | Next.js, Spring Boot, PostgreSQL, Docker Compose skeleton |
| 3 | Public movie browsing | 2 | Home collections, movie search, movie details, TMDB adapter |
| 4 | Authentication | 2 | Registration, login, logout, security tests |
| 5 | Watchlist | 3, 4 | Add/list/remove watchlist with ownership tests |
| 6 | Reviews | Owner confirms PRD-006 | Submit/edit/delete review with validation and ownership tests |
| 7 | Quality and accessibility | 3–6 | Responsive, accessible, error/loading/empty states; automated test suite |
| 8 | Deployment | 7 | Production configuration, deployment guide, smoke tests |

## Suggested delivery increments

- **Increment A:** Project setup and public movie discovery.
- **Increment B:** Authentication and personal watchlist.
- **Increment C:** Reviews only if approved.
- **Increment D:** Admin tools or other enhancements only after separate requirements approval.

Each increment must be decomposed into approved SPECs and TC cases. Do not treat this roadmap as a substitute for the task board.

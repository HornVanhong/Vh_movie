# Verification Report — Increment D backend (CHORE-019)

> **Date:** 2026-12-08
> **Requirement IDs:** FR-016–FR-028, FR-005, FR-011, FR-013, FR-014, NFR-002 (backend parts)
> **SPEC:** SPEC-006
> **Verifier:** Claude (developer + tester roles, `CHORE-019`)
> **Result:** Pass (backend scope). Requirement status unchanged; see Decision.

## Scope

Backend of SPEC-006 on branch `chore-018-admin-portal-requirements`, delivered in four increments:

| Increment | Commit | Content |
|---|---|---|
| 0 | `58af6c1` | Flyway `V5`, stored-state request authentication (FR-021) |
| 1 | `1fc5fde` | Audit log service and read-only viewer, `/api/v1/admin/**` rule + `@EnableMethodSecurity`, dashboard counts, `405` handler |
| 2 | `6062ce6` | User search, suspend/reactivate with refresh-token revocation |
| 3 | `b049c1c` | Review moderation, hidden-review public behaviour, owner edit refusal |
| 4 | this commit | `ADMIN_BOOTSTRAP_EMAIL` bootstrap, audit content check, config and SETUP docs |

Out of scope: frontend (`CHORE-020`, TC-092–TC-103).

## Environment

- macOS, Docker Desktop 29.2.0, Testcontainers PostgreSQL `16-alpine`, WireMock for TMDB.
- JDK 21.0.10 (`JAVA_HOME=$(/usr/libexec/java_home -v 21)`; the shell's default `JAVA_HOME` points to a missing JDK — see LESSONS_LEARNED).

## Commands executed and actual results

| Command | Result | Evidence |
|---------|--------|----------|
| `./backend/mvnw -f backend/pom.xml verify` | BUILD SUCCESS — 37 unit tests, 37 integration tests, 0 failures | Final run after increment 4 |
| `python3 .claude/hooks/trace_check.py` | `[guard:trace_check] OK` | Run after every increment |
| `python3 -m unittest discover -s .claude/hooks -p "test_*.py"` | OK | Guards unchanged |
| Log scan of the full `verify` output for bootstrap lines and test emails | Only the bootstrap tests' own runs log; no configured email appears | `grep "Admin bootstrap"` → 6 expected lines |

## Test cases

| TC ID | Result | Evidence / notes |
|-------|--------|-----------------|
| TC-066 | Pass | `admin/AdminAccessIT` — anonymous reads and writes (writes sent with a valid CSRF token, otherwise the CSRF filter answers `403` first) |
| TC-067 | Pass | `admin/AdminAccessIT` — `USER` gets `403` on all 4 reads and 2 writes; target unchanged, no audit |
| TC-068 | Pass | `admin/AdminAccessIT` |
| TC-069 | Pass | `admin/AdminAccessIT` — missing and wrong `X-CSRF-TOKEN` |
| TC-070 | Pass | `admin/AdminBootstrapIT` |
| TC-071 | Pass | `admin/AdminBootstrapRunnerUnitTest` (output capture) |
| TC-072 | Pass | `admin/AdminDashboardIT` |
| TC-073 | Pass | `admin/AdminUserManagementIT` — `%` and `_` matched literally |
| TC-074 | Pass | `admin/AdminUserManagementIT` — unknown enum values return the existing `400 MALFORMED_REQUEST` code; TC text updated |
| TC-075 | Pass | `admin/AdminUserManagementIT` |
| TC-076 | Pass | `admin/AdminUserManagementIT` |
| TC-077 | Pass | `admin/AdminUserManagementIT` |
| TC-078 | Pass | `auth/SuspensionEnforcementIT` |
| TC-079 | Pass | `admin/AdminAccessIT` — also suspended `ADMIN` → `401` |
| TC-080 | Pass | `auth/JwtAuthenticationFilterTest` |
| TC-081 | Pass | `admin/ReviewModerationIT` |
| TC-082 | Pass | `admin/ReviewModerationIT` — `updated_at` unchanged, `hidden_by_user_id` = admin |
| TC-083 | Pass | `admin/ReviewModerationIT` |
| TC-084 | Pass | `review/ReviewControllerIT` |
| TC-085 | Pass | `review/ReviewControllerIT` — moderation reason absent from the author's response |
| TC-086 | Pass | `review/ReviewControllerIT` — audit row survives review deletion |
| TC-087 | Pass | `audit/AuditAtomicityIT` — `@MockitoBean` repository (TC text updated) |
| TC-088 | Pass | `audit/AdminAuditLogIT` (all five actions, no PII) + `audit/AdminAuditRepositoryContractTest` |
| TC-089 | Pass | `audit/AdminAuditLogIT` |
| TC-090 | Pass | `audit/AdminAuditLogIT` + `common/GlobalExceptionHandlerTest` (`405` with `Allow` header) |
| TC-091 | Pass | `common/FlywayMigrationIT` (`V4` → `V5` on populated data, CHECK constraints) |

Existing suites (TC-001–TC-046 backend parts) still pass, including `AuthControllerSecurityTest` and `ReviewServiceUnitTest`, whose fixtures were updated for the new repository methods.

## Implementation notes and deviations from SPEC-006 wording

1. **Filters use JPQL with optional parameters, not JPA `Specification`s** (SPEC §2.3, §2.10). `JpaSpecificationExecutor` exposes `delete(Specification)`, which would break the "no delete path" guarantee for the audit repository; the same approach is used for users and reviews for consistency. Behaviour is as specified.
2. **The audit viewer (FR-028) moved from increment 4 to increment 1**, because the `405` test needs a real `GET /admin/audit-log` mapping.
3. **Unknown enum query values** return `400 MALFORMED_REQUEST` (existing handler) rather than `VALIDATION_ERROR`; FR-019/FR-022/FR-028 only require `400`.
4. **The bootstrap runner also logs `info` on promotion**; no line contains the email or a user ID.
5. **`fk_reviews_hidden_by`** is a named constraint in `V5` (ERD name); the SPEC sketch declared it inline. Same behaviour.

## Manual checks

None for the backend. NFR-006 manual checks (TC-103) belong to `CHORE-020`.

## Defects / follow-up tasks

- None open from the backend.
- `CHORE-020` (frontend) must consume `ReviewDto.hiddenByModerator`, handle `409 REVIEW_HIDDEN`, and include the owner's TC-101 navbar sweep.

## Decision

All 26 backend TCs for SPEC-006 pass. No requirement is promoted to `Verified` yet: FR-016, FR-018–FR-020, FR-022–FR-024, FR-026, FR-028 and NFR-006 also depend on frontend TCs, and Increment D is verified as a whole after `CHORE-020`. FR-005, FR-011, FR-013, FR-014, FR-017, FR-021, FR-025, FR-027 and NFR-002 have all their SPEC-006 TCs passing and can be promoted together with the rest of Increment D in the final verify report.

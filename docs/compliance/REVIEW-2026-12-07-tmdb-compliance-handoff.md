# Review Report and Handoff — TMDB Compliance Approval Preparation

> **Date:** 2026-12-07 · **Task:** CHORE-016 · **Role:** AI analyst → project owner
> **Scope:** documentation and analysis only.
> - No application code, database schema, migration, infrastructure or deployment changes.
> - TMDB has not been contacted.
> - D-2, D-3 and D-4 remain **pending owner approval**.
> - NFR-004 remains **Approved**. It is not Verified; the owner's manual acceptance checklist is still open.

## 1. Documents reviewed and updated

| Document | Action | Main changes |
|----------|--------|--------------|
| `docs/compliance/CR-OQ-FRD-010-credits-page.md` | Reviewed + updated (revision 2) | Checked against Terms §1.C and §3, the FAQ and the logos page (§7). Labelled AC-1–AC-3. Added AC-4 (logo unmodified), AC-5 (no endorsement wording), AC-6 (notice next to logo), AC-7 (static/public), AC-8 (footer link on all 9 routes, keyboard, focus visible) and AC-9 (exact link). Tightened TC-054–TC-056 and added TC-057. |
| `docs/compliance/TMDB-RETENTION-REMEDIATION-PLAN.md` | **New** | Technical plan R1–R6 with files, tables, services, migration SQL (not created), tests TC-058–TC-065, and risks |
| `docs/compliance/TMDB-DATA-RETENTION-PROPOSAL.md` | Reviewed, unchanged | Still the options document (W-A/W-B/W-C/W-D, I-B/I-C). The plan builds on W-A and I-B. |
| `docs/compliance/TMDB-CLARIFICATION-REQUEST-DRAFT.md` | Reviewed + rewritten (revision 2) | Q1–Q8: ID references, snapshot refresh, retention limit, image download/convert/cache/serve, backups, termination scope, non-commercial and future commercial classification, written record. All personal and account details are placeholders. |
| `docs/compliance/TMDB-COMMERCIAL-USE-QUESTIONS.md` | Reviewed + updated | Working classification "non-commercial portfolio project, pending TMDB confirmation"; new §2a separating current functionality from possible future features and stating which need an agreement or written permission |
| `docs/compliance/TMDB-COMPLIANCE.md` | Rewritten (revision 2) | 15 rules, each with requirement, current implementation, evidence, risk, required action and approval status. 7 compliant, 1 partly, 7 open, 2 high-risk. |
| `docs/compliance/REVIEW-2026-12-07-tmdb-compliance-handoff.md` | **New** (this file) | — |
| `TODO.md`, `DONE.md` | Updated | CHORE-016 claim → handoff |

**Not changed:**
- `docs/requirements/*` (protected; approved text stays until the owner approves the CRs)
- SPECs, TEST-PLAN and traceability (the proposed TCs are added only on approval)
- application code

## 2. Outstanding questions for the owner

| # | Question | Where |
|---|----------|-------|
| Q-O1 | Approve the `/credits` CR as revised (AC-1–AC-9, TC-054–TC-057)? | CR §8 |
| Q-O2 | Credits CR details: should the TMDB link also be the logo, and should "Credits" also appear in the mobile menu? | CR §7 open points (a), (b) |
| Q-O3 | When TMDB reports a watchlist movie as removed (404): clear the snapshot and keep the item, or delete the watchlist item? | Plan §4 step 3(c) |
| Q-O4 | Approve R1 (direct TMDB image loading) to go ahead now, independent of TMDB's reply? | Plan §1, §7 |
| Q-O5 | Approve the R4 design (30-day refresh / 150-day cleanup, nullable title) to go ahead after TMDB answers, or wait and decide between W-A and W-B? | Plan §4; proposal §7 |
| Q-O6 | Accept the R5 backup and log retention rules (≤ 150 days / ≤ 6 months) for the future deployment checklist? | Plan §5 |
| Q-O7 | Answer the 10 intended-use questions (operator, ads, fees, affiliate, donations, traffic, data reuse, AI, scale, country) | Commercial doc §3 |
| Q-O8 | Send the TMDB letter (revision 2) from the API-key account, then record the date and channel | Letter; register §4 |
| Q-O9 | Complete and sign the NFR-004 manual acceptance checklist | `docs/verify/VERIFY-2026-12-07-nfr004-manual-acceptance.md` §13 |

## 3. Recommended decisions

1. **Approve the Credits CR (revision 2).** It is low effort and closes C-6. Keep the separate text link and footer-only placement.
2. **Approve R1 now.** It removes the high-risk image hosting and re-encoding (C-9) and the open proxy. It does not depend on TMDB's reply, because direct loading is the conservative option either way.
3. **Send the TMDB letter before starting R4.** Approve the R4 design in principle, with the thresholds finalized from TMDB's answers to Q2/Q3. If TMDB rejects snapshots, switch to W-B.
4. **Accept the R5/R6 rules** as deployment-phase prerequisites, documented now and configured only when deployment is authorized.
5. **Keep VH Movie non-commercial.** Add nothing from the commercial doc §2a "future" table until TMDB confirms in writing (Q7).

## 4. Proposed implementation scope (only after explicit approval)

| Package | Contents | Requirement and doc updates first | Proposed tests |
|---------|----------|-----------------------------------|----------------|
| P1 — Credits page (D-2) | `/credits` static page; footer "Credits" link | NFR-004 amendment (FRD change log), SPEC-001 addendum, TEST-PLAN, traceability | TC-054–TC-057 + NFR-004 owner checklist row |
| P2 — Direct TMDB images (D-3 R1) | `TmdbImage` wrapper (`unoptimized`); 6 call sites; remove `image.tmdb.org` from `remotePatterns` | SPEC-001/002/004 notes, PD-006 | TC-058–TC-060 |
| P3 — Snapshot retention (D-3 R4) | Retention migration (next free version; `V5` is taken by the admin portal, PD-022), entity/repository/service changes, scheduled job, config, nullable title in DTO/UI | FR-007, FR-008, SPEC-004, PD-006, NFR-003 extension, openapi, ERD | TC-061–TC-065 |
| P4 — Runbooks (D-3 R5/R6) | Backup/log retention and termination cleanup in the deployment docs | Deployment documentation (when authorized) | Manual checklist |

Order: P1 and P2 (independent, small) → send letter → P3 after the reply → P4 with deployment.

## 5. Affected files and database tables (if approved)

**Frontend:**
- **New:** `src/app/credits/page.tsx`, `src/components/movies/TmdbImage.tsx`
- **Modified:**
  - `src/components/layout/Footer.tsx`
  - `src/components/movies/MovieCard.tsx`, `HeroBanner.tsx`, `MovieDetailClient.tsx`
  - `src/components/watchlist/WatchlistClient.tsx`
  - `src/types/watchlist.ts`
  - `next.config.ts`
- **Tests:**
  - `tests/components/*` (Credits, image src, watchlist fallback)
  - `tests/e2e/nfr004-responsive-a11y.spec.ts` (9-route matrix, Credits link)
  - a new image-request e2e spec

**Backend:**
- **New:**
  - `db/migration/V<next>__watchlist_snapshot_retention.sql` (`V5` taken by the admin portal, PD-022)
  - `watchlist/service/WatchlistSnapshotRetentionJob.java`
  - scheduling, `Clock` and retention-properties config
- **Modified:**
  - `watchlist/domain/WatchlistItemEntity.java`
  - `watchlist/repository/WatchlistRepository.java`
  - `watchlist/service/WatchlistService.java`
  - `watchlist/dto/WatchlistItemDto.java`
  - `application.yml`, `application-test.yml`
- **Tests:**
  - `WatchlistServiceUnitTest`
  - a new job unit test
  - `WatchlistControllerIT` / a new migration and retention IT (Testcontainers + WireMock)

**Database tables:**
- `watchlist_items`: new `snapshot_refreshed_at`; `movie_title` becomes nullable; new index.
- `reviews`: no change; `tmdb_movie_id` kept as a durable reference, pending Q1.
- `users`, `refresh_tokens`: no change.

**Docs:**
- FRD (NFR-004, FR-007, FR-008, NFR-003)
- PRODUCT-DECISIONS (PD-006)
- SPEC-001/002/004
- `openapi.yaml`, `DATABASE-ERD.md`
- TEST-PLAN, traceability
- the NFR-004 verify report (`/credits` row)

## 6. Test plan (proposed; added to TEST-PLAN only on approval)

| TC | Package | Level | Purpose |
|----|---------|-------|---------|
| TC-054 | P1 | unit | Credits content: h1, official logo, exact notice next to logo, exact link, no endorsement wording |
| TC-055 | P1 | e2e | Footer Credits link on 9 routes × 3 widths × 2 auth states: Tab-reachable, focus visible, opens `/credits` |
| TC-056 | P1 | e2e | `/credits` overflow, logo prominence, logo unmodified (style, aspect, asset hash) |
| TC-057 | P1 | e2e | `/credits` renders with all `/api/v1` requests failing |
| TC-058 | P2 | unit | TMDB `img.src` points to `image.tmdb.org`, never `/_next/image` |
| TC-059 | P2 | e2e | No `/_next/image?url=…image.tmdb.org` requests on any route |
| TC-060 | P2 | e2e | `/_next/image` rejects TMDB URLs (400) |
| TC-061 | P3 | unit | 30-day refresh threshold; TMDB failure keeps the snapshot |
| TC-062 | P3 | unit | 150-day cleanup; ID kept; batch limit |
| TC-063 | P3 | integration | Retention migration on populated data (backfill, nullability) |
| TC-064 | P3 | integration | Job against WireMock TMDB: 200 / 404 / 429 / timeout |
| TC-065 | P3 | unit + e2e | `movieTitle: null` UI fallback and accessible names |

**Regression for every package:** full Vitest, Playwright (including TC-039, TC-046, TC-047–TC-053), backend `mvnw verify` (Testcontainers), typecheck, lint, build, guards, `trace_check`.

## 7. Risks and dependencies

| Risk / dependency | Impact | Mitigation |
|-------------------|--------|------------|
| TMDB answers late or not at all | P3 thresholds uncertain | P1/P2 do not depend on it. Keep the pre-launch gate closed; W-B is the fallback that needs no snapshot clarification. |
| TMDB treats IDs as retention-limited (Q1) | Watchlists and reviews could not persist > 6 months; redesign | Owner decision at that point; no work assumed |
| Direct images are larger than WebP | Slower image loads | Smallest TMDB size per context; TMDB CDN |
| Scheduled job on several instances | Duplicate refresh, extra TMDB calls | Single instance today; ShedLock if scaled |
| TMDB rate limits during refresh | 429s | Bounded batches, delay, Caffeine reuse, failure-tolerant |
| Nullable `movie_title` | UI and API consumers must handle null | DTO/openapi update; TC-065 |
| Backups outside the app's control after deployment | Retention breach | R5 rule in the deployment checklist |
| `/credits` adds a 9th route to NFR-004 | The owner's manual checklist grows | Row added on CR approval; NFR-004 stays Approved until owner sign-off |
| TMDB pages change | Register out of date | Re-check sources before launch (register §1) |

## 8. Status at handoff

- D-2, D-3 and D-4: **pending owner approval**. Nothing implemented beyond D-1.
- NFR-004: **Approved** (not Verified). Owner manual checklist and sign-off pending.
- Production security requirements: unchanged and still apply.
- No deployment, infrastructure or new development phase was started.
